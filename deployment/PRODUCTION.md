# Production deployment

This deployment runs on an Amazon Linux 2023 EC2 instance. Docker Compose
(`compose.prod.yaml`) runs the frontend, backend, and MySQL containers. The
frontend publishes its HTTP port only on the instance loopback interface
(`127.0.0.1:8081`); the backend and database are not published to the host.
Host Nginx accepts public HTTP/HTTPS traffic and proxies it to the frontend.
The public site is `https://taskmanager-norbu.duckdns.org`.

## EC2, DNS, and firewall

1. Launch the instance with an Amazon Linux 2023 AMI and install Docker Engine
   with the Docker Compose plugin, following the current AWS/Docker instructions
   for AL2023. Ensure the login user can run Docker commands.
2. In the EC2 security group, add inbound TCP rules:
   - Port 22 from your current administration IP/CIDR only.
   - Ports 80 and 443 from `0.0.0.0/0` so public HTTP and HTTPS clients can
     connect. Add equivalent IPv6 rules only if the instance has IPv6 configured.
   Do not expose ports 8081, 8080, or 3306.
3. In DuckDNS, set `taskmanager-norbu.duckdns.org` to the instance's current
   public IPv4 address. Confirm it resolves before requesting a certificate:

   ```sh
   dig +short taskmanager-norbu.duckdns.org A
   curl -4 https://checkip.amazonaws.com
   ```

   The addresses should match. Keep the DuckDNS record updated if the EC2
   public IPv4 changes; an Elastic IP avoids changes when the instance stops
   and starts (subject to AWS allocation and association). A reboot normally
   retains the address, but do not assume the address is permanent.

## Start the production containers

From the deployed repository directory, create `.env.prod` from
`.env.prod.example` and set unique production values for all required
credentials. Do not commit the file or place secrets in shell history. Keep it
readable only by the deployment user:

```sh
cp .env.prod.example .env.prod
chmod 600 .env.prod
${EDITOR:-vi} .env.prod
```

Set `CORS_ALLOWED_ORIGINS` to the exact browser origin, with scheme and no
trailing slash:

```text
CORS_ALLOWED_ORIGINS=https://taskmanager-norbu.duckdns.org
```

Then start the stack:

```sh
docker compose -f compose.prod.yaml --env-file .env.prod up -d
docker compose -f compose.prod.yaml --env-file .env.prod ps
```

When an environment value changes, Compose must recreate the affected
container to apply it. In particular, after changing `CORS_ALLOWED_ORIGINS`,
recreate the backend:

```sh
docker compose -f compose.prod.yaml --env-file .env.prod up -d --force-recreate backend
```

## Install and configure Nginx

Install and enable the host Nginx service:

```sh
sudo dnf install -y nginx
sudo systemctl enable --now nginx
```

Copy the initial HTTP-only configuration from the repository to Nginx's
`conf.d` directory, then validate and reload:

```sh
sudo cp deployment/nginx/task-manager.conf.example /etc/nginx/conf.d/task-manager.conf
sudo nginx -t
sudo systemctl reload nginx
```

The template's `server_name` is the production DuckDNS name and its proxy
upstream is the frontend's loopback binding. Verify DNS and HTTP reachability
before proceeding:

```sh
curl -I http://taskmanager-norbu.duckdns.org/
```

## Enable HTTPS with Let's Encrypt

Install Certbot and its Nginx plugin in an isolated Python virtual environment.
This avoids relying on Certbot packages that may not be present in the
configured AL2023 repositories:

```sh
sudo dnf install -y python3 python3-devel augeas-devel gcc cronie
sudo python3 -m venv /opt/certbot
sudo /opt/certbot/bin/pip install --upgrade pip
sudo /opt/certbot/bin/pip install certbot certbot-nginx
sudo ln -s /opt/certbot/bin/certbot /usr/local/bin/certbot
```

If a system dependency is unavailable, consult the current Certbot installation
instructions for a supported AL2023-compatible package; do not enable an
unrelated distribution's repository.

With ports 80 and 443 open, DNS pointing to this instance, and the HTTP site
reachable, request and install the certificate:

```sh
sudo certbot --nginx -d taskmanager-norbu.duckdns.org
```

Follow the prompts for a valid contact email and the terms of service. When
asked, choose the option to redirect HTTP traffic to HTTPS. The Nginx plugin
installs the certificate, updates the Nginx server configuration, and adds
HTTP-to-HTTPS redirection; it may modify the copied template. Review the
result, then verify and reload Nginx:

```sh
sudo nginx -t
sudo systemctl reload nginx
sudo certbot certificates
```

For automatic renewal with this virtual-environment installation, enable cron
and install a twice-daily renewal job:

```sh
sudo systemctl enable --now crond
echo '0 0,12 * * * root /opt/certbot/bin/python -c "import random; import time; time.sleep(random.random() * 3600)" && /opt/certbot/bin/certbot renew -q' | sudo tee /etc/cron.d/certbot-renew
sudo chmod 644 /etc/cron.d/certbot-renew
sudo certbot renew --dry-run
```

The dry run verifies renewal without replacing the live certificate. Certbot's
Nginx integration reloads Nginx when it renews a certificate.

## Verify and troubleshoot

Run these checks on the instance:

```sh
docker compose -f compose.prod.yaml --env-file .env.prod ps
docker compose -f compose.prod.yaml --env-file .env.prod logs --tail=100 frontend backend mysql
sudo systemctl status nginx --no-pager
sudo nginx -t
sudo journalctl -u nginx -n 100 --no-pager
sudo ss -ltnp
dig +short taskmanager-norbu.duckdns.org A
curl -I http://taskmanager-norbu.duckdns.org/
curl -I https://taskmanager-norbu.duckdns.org/
curl -sS -o /dev/null -w '%{http_code}\n' https://taskmanager-norbu.duckdns.org/
```

Expected behavior: HTTP redirects to HTTPS; HTTPS serves the frontend; the
frontend proxies `/api/` requests to the backend within the Compose network.
The host should listen publicly on 80/443, while Docker publishes the frontend
only on `127.0.0.1:8081`.

If the domain does not resolve to the instance, correct the DuckDNS A record
and allow DNS time to propagate. If HTTP or certificate validation fails,
check the security group, DNS result, Nginx configuration, and Nginx service
logs. If the site returns a gateway error, check that the frontend container
is healthy and port 8081 is listening locally. For API/CORS failures, check
the backend logs and exact `CORS_ALLOWED_ORIGINS` value, then recreate the
backend as shown above. If HTTPS fails or renewal dry-run fails, check
Certbot's certificate status, timer, DNS, and inbound port 80/443 reachability.
After a stop/start that changes the instance's public IPv4, update DuckDNS and
confirm DNS again.
