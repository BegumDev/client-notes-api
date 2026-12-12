# client-notes-api.

This project uses Quarkus, the Supersonic Subatomic Java Framework.

If you want to learn more about Quarkus, please visit its website: https://quarkus.io/ .

## Running the application in dev mode

You can run your application in dev mode that enables live coding using:
```shell script
./mvnw compile quarkus:dev
```

> **_NOTE:_**  Quarkus now ships with a Dev UI, which is available in dev mode only at http://localhost:8080/q/dev/.

## Packaging and running the application

The application can be packaged using:
```shell script
./mvnw package
```
It produces the `quarkus-run.jar` file in the `target/quarkus-app/` directory.
Be aware that it’s not an _über-jar_ as the dependencies are copied into the `target/quarkus-app/lib/` directory.

The application is now runnable using `java -jar target/quarkus-app/quarkus-run.jar`.

If you want to build an _über-jar_, execute the following command:
```shell script
./mvnw package -Dquarkus.package.type=uber-jar
```

The application, packaged as an _über-jar_, is now runnable using `java -jar target/*-runner.jar`.

## Creating a native executable

You can create a native executable using: 
```shell script
./mvnw package -Dnative
```

Or, if you don't have GraalVM installed, you can run the native executable build in a container using: 
```shell script
./mvnw package -Dnative -Dquarkus.native.container-build=true
```

You can then execute your native executable with: `./target/client-notes-api-1.0.0-SNAPSHOT-runner`

If you want to learn more about building native executables, please consult https://quarkus.io/guides/maven-tooling.

## Related Guides

- Hibernate ORM with Panache ([guide](https://quarkus.io/guides/hibernate-orm-panache)): Simplified JPA/Hibernate data access layer with active record and repository patterns
- SmallRye Health ([guide](https://quarkus.io/guides/smallrye-health)): Monitor service health
- Flyway ([guide](https://quarkus.io/guides/flyway)): Handle your database schema migrations
- JDBC Driver - PostgreSQL ([guide](https://quarkus.io/guides/datasource)): Connect to the PostgreSQL database via JDBC
- REST Jackson ([guide](https://quarkus.io/guides/rest#json-serialisation)): Jackson serialization support for Quarkus REST. This extension is not compatible with the quarkus-resteasy extension, or any of the extensions that depend on it
- Micrometer Registry Prometheus ([guide](https://quarkus.io/guides/micrometer)): Enable Prometheus support for Micrometer

## Architecture & Scope
This service is designed as a single-tenant personal notes microservice (or internal backend service intended to sit behind an API gateway). Multi-user authentication and tenant isolation are intentionally out of scope so the project focuses on automated CI/CD, Ansible + K3s orchestration, and Cucumber BDD acceptance gates.

## Local Development

Docker Compose runs PostgreSQL 16 and the API on `http://localhost:8085`. Set the database credentials in an ignored `.env` file before starting the stack:

```dotenv
DB_NAME=clientnotes
DB_USER=notesuser
DB_PASSWORD=replace-with-a-local-password
```

Compose defaults to the `prod` profile; set `QUARKUS_PROFILE=dev` in `.env` when you need the Quarkus development UI.

Start and stop the stack with:

```shell
docker compose up -d
docker compose down
```

The API uses Quarkus Dev Services (Testcontainers with PostgreSQL 16) when run or tested outside the `prod` profile. Compose and Kubernetes provide the canonical `QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_DATASOURCE_USERNAME`, and `QUARKUS_DATASOURCE_PASSWORD` environment variables.

## CI/CD and Monitoring

`Jenkinsfile.ci` runs `mvn verify` (unit tests, PostgreSQL-backed Quarkus tests, Flyway migrations, and JaCoCo) followed by SonarCloud analysis and a blocking quality-gate check before publishing the numbered and `latest` Docker tags. Configure the GitHub push webhook trigger and the Jenkins credentials `sonarqube-token` and `dockerhub-creds`.

`Jenkinsfile.cd` deploys through the Ansible controller (`ec2-host`) to the private K3s inventory. Its `QA_API_URL` and `PROD_API_URL` parameters are the public NodePort addresses. Configure `ec2-ssh-key`, `db-creds`, and `grafana-admin-password` in Jenkins; use a Grafana password of at least 16 characters. Remote deployment keys and temporary variables are removed in `post { always { ... } }` cleanup.

The monitoring playbook runs on the Ansible controller, where Prometheus and Grafana are kept separate from the K3s control plane. It scrapes `/q/metrics` on both NodePorts. Allow inbound TCP ports 9090 and 3000 only from trusted assessment/administrator addresses in the controller's security group; the controller also needs outbound access to both API NodePorts.

Restrict the Kubernetes NodePort ingress rules to the Jenkins host and monitoring controller wherever possible. The public QA endpoint must also be reachable from the Jenkins host for the verification/BDD gate.

PostgreSQL uses node-local `local-path` storage pinned to `k8s-worker1`. If an existing PVC is already bound to another node, migrate its data before applying the new pin.
