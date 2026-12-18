# Client Engagement Notes API (`client-notes-api`) test 

`client-notes-api` is a lightweight RESTful microservice designed for client-facing developers (Forward Deployed Engineers / Solutions Engineers) to record, query, update, and clean up engagement context notes per client. It provides an immediate, structured view of where work was last left off, active blockers, workarounds, and engagement status across handoffs.

## Technology Stack test 
- **Language & Runtime:** Java 21
- **Framework:** Quarkus (REST Jackson, Hibernate ORM with Panache)
- **Database & Migrations:** PostgreSQL 16 + Flyway SQL Migrations
- **Testing & Quality:** JUnit 5, REST Assured, Cucumber BDD, Testcontainers (PostgreSQL), JaCoCo, SonarQube Cloud
- **Observability & Monitoring:** SmallRye Health (`/q/health`), Micrometer Prometheus (`/q/metrics`), Prometheus (`:9090`), Grafana (`:3000`)
- **Infrastructure & CI/CD:** AWS EC2 (Amazon Linux 2023), K3s (3-node cluster), Ansible, Docker, Docker Compose, Jenkins Declarative Pipelines

---

## 1. Infrastructure Topology (AWS Cloud — `eu-north-1`)

The platform runs across four AWS EC2 Amazon Linux 2023 (`t3.small`) instances communicating over a private AWS VPC (`172.31.0.0/16`) alongside an isolated local development workstation:

| Environment / Node Role | Instance / Host | Instance Type | Private VPC IP | Public IPv4 | Purpose & Workloads |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Dev (Local)** | Developer Laptop (WSL2) | Local Machine | `localhost` | N/A | Local development, coding, and containerized testing via `compose.yaml` (`:8085`). |
| **CI/CD & Ansible Controller** | Jenkins Container (`jenkins`) | Local Docker Host | `localhost` | N/A | Orchestrates `Jenkinsfile.infra`, `Jenkinsfile.ci`, and `Jenkinsfile.cd`, runs Ansible directly, and spawns ephemeral Maven build containers. |
| **K8s Control Plane** | `k8s-master` | `t3.small` | `172.31.5.248` | `16.192.192.11` | Manages the K3s cluster state, API server (`:6443`), namespaces (`qa`, `prod`), secrets, and scheduling. |
| **K8s Worker Node 1** | `k8s-worker1` | `t3.small` | `172.31.13.163` | `16.16.94.36` | Runs application and database pods; exposes `NodePort` services (`:30082` QA, `:30080` Prod). |
| **K8s Worker Node 2** | `k8s-worker2` | `t3.small` | `172.31.13.151` | `16.170.15.25` | Provides multi-node High Availability (HA) by running distributed production replicas across nodes. |
| **Monitoring Server** | `monitoring-server` | `t3.small` | `172.31.5.214` | `13.53.50.198` | Runs containerized **Prometheus** (`:9090`) and **Grafana** (`:3000`) scraping QA and Prod `/q/metrics` over the private VPC. |

---

## 2. Infrastructure Provisioning (`Jenkinsfile.infra` & Ansible) testing

Infrastructure bootstrapping is decoupled from daily application releases into a dedicated, idempotent pipeline (`Jenkinsfile.infra`):
- **`ansible/inventory.ini`:** Defines the `k8s_master`, `k8s_workers`, and `monitoring` host groups along with their public and private VPC IPs.
- **`ansible/setup-cluster.yml`:**
  - Installs baseline utilities (`git`, `jq`, `tar`) across all four Amazon Linux 2023 nodes.
  - Bootstraps K3s server on `k8s-master`, joins `k8s-worker1` and `k8s-worker2`, verifies all 3 nodes are `Ready`, and creates the `qa` and `prod` namespaces.
  - Installs Docker on `monitoring-server`, configures Prometheus to scrape both QA (`172.31.5.248:30082`) and Prod (`172.31.5.248:30080`) `/q/metrics`, and launches Prometheus and Grafana containers.

---

## 3. Continuous Integration (`Jenkinsfile.ci`)

Triggered automatically via **GitHub Webhook** whenever code is pushed to `main`:

### A. Ephemeral Build & Test Agent (Docker-outside-of-Docker)
- Jenkins dynamically spins up an isolated container (`maven:3.9.9-eclipse-temurin-21`) and mounts `/var/run/docker.sock`.
- **Quarkus Dev Services (Testcontainers)** automatically spins up an ephemeral `postgres:16-alpine` container during testing, runs Flyway migrations, and executes automated JUnit 5 and RestAssured tests (`mvn -B verify -DskipITs=false`) before packaging `target/quarkus-app/quarkus-run.jar`.

### B. Static Code Analysis & Quality Gate (SonarQube Cloud)
- **Live SonarQube Dashboard:** [https://sonarcloud.io/dashboard?id=BegumDev_client-notes-api](https://sonarcloud.io/dashboard?id=BegumDev_client-notes-api)
- **JaCoCo** generates test coverage metrics (`target/jacoco.exec`), and the SonarQube Maven scanner uploads coverage, code smells, and security hotspot analysis to SonarQube Cloud.

### C. Immutable Image Build & Docker Hub Registry Push
- **`compose.yaml` vs. `Dockerfile`:** `compose.yaml` is strictly for local development (`dev`), orchestrating PostgreSQL 16 and the API together locally. In CI, Jenkins uses **`Dockerfile`** (`FROM eclipse-temurin:21-jre-alpine`) to package *only* the compiled Quarkus API into an immutable container image.
- Jenkins tags the image with its unique build number (`begumdev/client-notes-api:<BUILD_NUMBER>`) and `:latest`, pushes both to **Docker Hub**, and triggers the downstream **`client-notes-cd`** pipeline passing `IMAGE_TAG=<BUILD_NUMBER>`.

---

## 4. Continuous Delivery (`Jenkinsfile.cd` & Kubernetes)

### A. Multi-Environment Isolation via Kubernetes Namespaces
- **Dev** runs locally via Docker Compose (`compose.yaml`).
- **QA and Prod** share the **3-node K3s cluster** and are isolated using **Kubernetes Namespaces (`-n qa` and `-n prod`)**, each with its own deployments, PostgreSQL instance, `db-secret`, and `NodePort`.

### B. Multi-Environment Deployment & Promotion Flow
1. **QA Rollout (`target_env=qa`):**
   - Jenkins executes Ansible directly using `ec2-ssh-key` credentials to deploy **`begumdev/client-notes-api:<IMAGE_TAG>`** (`1` replica on `NodePort 30082`) and **`postgres:16-alpine`** (`ClusterIP :5432`) into the `qa` namespace.
2. **QA Verification & BDD Gate:**
   - Jenkins verifies live QA readiness (`/q/health/ready`) and runs **Cucumber BDD acceptance tests** against QA before allowing promotion.
3. **Human-in-the-Loop Approval Gate:**
   - Jenkins pauses at a manual **`Approve Live Release`** gate requiring explicit sign-off before updating Production.
4. **Zero-Downtime Production Promotion (`target_env=prod`):**
   - Upon approval, Ansible rolls out that **exact same verified image tag (`:<IMAGE_TAG>`)** + `postgres:16-alpine` into the **`prod` namespace**, scaled to **`2` HA replicas** across the worker nodes on `NodePort 30080`.

---

## 5. Live Environment & Monitoring Endpoints

In K3s, `NodePort` services (`:30082` QA, `:30080` Prod) expose the assigned port across **all cluster nodes**, while `kube-proxy` routes incoming traffic internally to the active pods. To ensure reliable access on networks that block custom TCP ports (such as university Wi-Fi or mobile data), **port 80** Ingress/Nginx proxy URLs (`nip.io`) are also configured:

| Environment / Service | Pod / Container Distribution | Endpoint | Port 80 URL (Recommended / Firewall-Friendly) | Direct NodePort / Port URL (Backup) |
| :--- | :--- | :--- | :--- | :--- |
| **QA** (`namespace: qa`) | `1` API pod + `1` Postgres pod | **Swagger UI** | `http://qa.16.16.94.36.nip.io/q/swagger-ui/#/` | `http://16.16.94.36:30082/q/swagger-ui` |
| **QA** (`namespace: qa`) | `1` API pod + `1` Postgres pod | **Readiness Health** | `http://qa.16.16.94.36.nip.io/q/health/ready` | `http://16.16.94.36:30082/q/health/ready` |
| **QA** (`namespace: qa`) | `1` API pod + `1` Postgres pod | **Prometheus Metrics** | `http://qa.16.16.94.36.nip.io/q/metrics` | `http://16.16.94.36:30082/q/metrics` |
| **Production** (`namespace: prod`) | `2` HA API pods + `1` Postgres pod | **Swagger UI** | `http://prod.16.16.94.36.nip.io/q/swagger-ui/#/` | `http://16.16.94.36:30080/q/swagger-ui` |
| **Production** (`namespace: prod`) | `2` HA API pods + `1` Postgres pod | **Readiness Health** | `http://prod.16.16.94.36.nip.io/q/health/ready` | `http://16.16.94.36:30080/q/health/ready` |
| **Production** (`namespace: prod`) | `2` HA API pods + `1` Postgres pod | **Prometheus Metrics** | `http://prod.16.16.94.36.nip.io/q/metrics` | `http://16.16.94.36:30080/q/metrics` |
| **Prometheus** | `prom/prometheus:latest` | **Metrics UI & Targets** | `http://prometheus.13.53.50.198.nip.io/targets` | `http://13.53.50.198:9090` |
| **Grafana** | `grafana/grafana:latest` | **Dashboards UI** | `http://grafana.13.53.50.198.nip.io` | `http://13.53.50.198:3000` |

---

## 6. Architectural Decision: Stateless Backend Image vs. Decoupled Database

- **Stateless Application Image (`begumdev/client-notes-api`):** The application `Dockerfile` packages *only* the compiled Quarkus API—never PostgreSQL. Baking a database into an application container breaks horizontal scaling (multiple API replicas would have split, out-of-sync databases) and causes data loss every time containers are replaced during rolling updates.
- **Externalized Configuration (`DB_URL`):** Following Twelve-Factor App principles, the API connects to PostgreSQL dynamically via injected `DB_URL`, `DB_USER`, and `DB_PASSWORD` secrets (`%prod.quarkus.datasource.jdbc.url`).
- **Environment Parity & Cloud Portability:**
  - **Local Dev:** `compose.yaml` pairs the API image with a local `postgres:16-alpine` container.
  - **K3s (QA & Prod):** `k8s/db.yaml` deploys an isolated PostgreSQL pod backed by a Kubernetes `PersistentVolumeClaim` (`local-path`) per namespace (`qa` and `prod`), avoiding managed database costs while preserving full deployment parity.
  - **Enterprise Cloud Migration (AWS RDS):** Because database connectivity is decoupled via `DB_URL`, migrating to a managed service like **AWS RDS for PostgreSQL** requires only updating the Kubernetes secret—with zero application code changes or image rebuilds.