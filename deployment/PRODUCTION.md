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

The production Docker commands below use `sudo`, matching the existing EC2
deployment where Docker is administered as root:

```sh
sudo docker compose -f compose.prod.yaml --env-file .env.prod up -d
sudo docker compose -f compose.prod.yaml --env-file .env.prod ps
```

The Compose file defaults to the existing `1.0.0` image tags when
`BACKEND_IMAGE_TAG` and `FRONTEND_IMAGE_TAG` are absent. CD writes the
successfully deployed immutable commit tags into `.env.prod`, so later Compose
commands continue to use those same versions. It updates only those two entries
atomically, removes duplicate tag entries, and preserves all other environment
values, credentials, ownership, and file permissions.

When an environment value changes, Compose must recreate the affected
container to apply it. In particular, after changing `CORS_ALLOWED_ORIGINS`,
recreate the backend:

```sh
sudo docker compose -f compose.prod.yaml --env-file .env.prod up -d --force-recreate backend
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

## Continuous deployment

`.github/workflows/cd.yml` runs only after a successful `CI` workflow run caused
by a push to `main`. The CI workflow named `CI` must exist on the default branch
for GitHub's `workflow_run` trigger to fire. Stale successful runs are skipped
if their commit is no longer the head of `main`. The workflow checks out the
CI run's exact commit, builds and publishes both images tagged with its full
commit SHA for `linux/amd64`, then uses GitHub OIDC temporary credentials and
AWS Systems Manager Run Command to deploy. Configure the GitHub repository
variables `AWS_ROLE_ARN`, `AWS_REGION`, and `EC2_INSTANCE_ID`, and the
repository secrets `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN`. The EC2 instance
must be online and registered as an SSM managed node.

Before enabling the workflow:

- Configure the AWS IAM OIDC provider for `token.actions.githubusercontent.com`
  and trust only this repository's `main` branch subject
  (`repo:tsenority/task-manager:ref:refs/heads/main`, or the equivalent subject
  format configured for this repository). `workflow_run` executes the CD
  workflow from the repository default branch; the job also checks that its
  `GITHUB_REF` is `refs/heads/main` before requesting OIDC credentials. Keep
  `main` as the default branch for a main-only IAM trust policy. The assumed
  role needs `ssm:SendCommand` limited to the EC2 instance and regional
  `AWS-RunShellScript` document, and `ssm:GetCommandInvocation` for polling.
  Do not grant broad EC2, SSM, or long-term credential permissions.
- Attach an EC2 instance profile that allows Systems Manager connectivity
  (normally `AmazonSSMManagedInstanceCore`), and ensure the SSM agent is running.
- Ensure `/home/ec2-user/task-manager` contains `compose.prod.yaml` and the
  private `.env.prod`. SSM Run Command executes as root and runs Docker
  directly, matching the existing `sudo docker compose` deployment; it does
  not depend on `ec2-user` Docker group membership. Compose deploys only the
  backend and frontend; it does not recreate MySQL, alter the persistent
  database volume, or change Nginx/certificates.
- The Docker Hub repositories are expected to be public, so the EC2 instance
  needs no registry login. If either repository is private, provision
  read-only Docker Hub credentials for the root Docker client on the instance
  using a secure method before deployment. Do not send registry credentials
  through SSM or put them in `.env.prod`. The GitHub Docker Hub credentials
  are used only to publish images.
- Enable immutable tags for full 40-character lowercase commit SHA tags in both
  Docker Hub repositories. The workflow publishes `linux/amd64` images so they
  match the x86_64 EC2 host.

The workflow waits for SSM completion, retries the backend readiness probe
through the frontend proxy, and then retries a public HTTPS check. Only after
backend readiness succeeds does it atomically persist both new image tags in
`.env.prod`. Failed deployments attempt to restore the previous application
containers; if the public HTTPS check fails after the tags were saved, the
workflow requests an SSM rollback and restores the previous persistent tags.
The workflow reports command IDs and statuses but does not copy SSM output into
GitHub logs.

### Rollback

Use the previous backend and frontend tags from the last known-good deployment.
The tags are stored in `.env.prod`; update them atomically before recreating
only the application containers. This example replaces the two tag entries
without changing other environment values or duplicating entries:

```sh
cd /home/ec2-user/task-manager
sudo python3 - .env.prod <previous-backend-tag> <previous-frontend-tag> <<'PY'
import os
import re
import stat
import sys
import tempfile

path = os.fsencode(sys.argv[1])
values = {
    b"BACKEND_IMAGE_TAG": sys.argv[2].encode("ascii"),
    b"FRONTEND_IMAGE_TAG": sys.argv[3].encode("ascii"),
}
if any(re.fullmatch(rb"[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}", value) is None for value in values.values()):
    raise SystemExit("Invalid image tag.")
original_stat = os.stat(path)
with open(path, "rb") as source:
    lines = source.readlines()
pattern = re.compile(rb"^\s*(?:export\s+)?(BACKEND_IMAGE_TAG|FRONTEND_IMAGE_TAG)\s*=")
updated, written = [], set()
newline = next((b"\r\n" if line.endswith(b"\r\n") else b"\n" for line in lines if line.endswith((b"\n", b"\r"))), b"\n")
for line in lines:
    match = pattern.match(line)
    if match is None:
        updated.append(line)
        continue
    key = match.group(1)
    if key in written:
        continue
    ending = b"\r\n" if line.endswith(b"\r\n") else b"\n" if line.endswith(b"\n") else b""
    updated.append(key + b"=" + values[key] + ending)
    written.add(key)
for key in values:
    if key not in written:
        if updated and not updated[-1].endswith((b"\n", b"\r")):
            updated[-1] += newline
        updated.append(key + b"=" + values[key] + newline)
descriptor, temporary = tempfile.mkstemp(prefix=b".env.prod.", dir=os.path.dirname(path))
try:
    os.fchown(descriptor, original_stat.st_uid, original_stat.st_gid)
    os.fchmod(descriptor, stat.S_IMODE(original_stat.st_mode))
    with os.fdopen(descriptor, "wb") as target:
        target.writelines(updated)
        target.flush()
        os.fsync(target.fileno())
    os.replace(temporary, path)
finally:
    if os.path.exists(temporary):
        os.unlink(temporary)
PY

sudo docker compose --env-file .env.prod -f compose.prod.yaml pull backend frontend
sudo docker compose --env-file .env.prod -f compose.prod.yaml up \
  -d --no-deps --force-recreate backend frontend
```

Replace both placeholders with the actual prior image tags (they may differ).
The `sudo` commands preserve the file's existing owner and permissions. This
leaves all other `.env.prod` values, MySQL, its persistent volume, host Nginx,
and HTTPS certificates unchanged. Re-run the production verification commands
below after rollback.

## Verify and troubleshoot

Run these checks on the instance:

```sh
sudo docker compose -f compose.prod.yaml --env-file .env.prod ps
sudo docker compose -f compose.prod.yaml --env-file .env.prod logs --tail=100 frontend backend mysql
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
