# CIB seven Hello World

[![Maven Build](https://github.com/dboeckli/workflow-cib7-hello-world/actions/workflows/maven-build.yml/badge.svg)](https://github.com/dboeckli/workflow-cib7-hello-world/actions/workflows/maven-build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-cib7-hello-world&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-cib7-hello-world)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-cib7-hello-world&metric=coverage)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-cib7-hello-world)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-cib7-hello-world&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-cib7-hello-world)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-cib7-hello-world&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-cib7-hello-world)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=dboeckli_workflow-cib7-hello-world&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=dboeckli_workflow-cib7-hello-world)

## Abstract

`workflow-cib7-hello-world` is a Spring Boot reference application built on **CIB seven** — the open-source
successor of Camunda 7. It runs an executable BPMN 2.0 process (`hello-world-process`) that showcases the main
building blocks of the CIB seven engine:

- **User task** (`say-hello`) with candidate user and an execution listener
- **Java delegates** (input validation, say-hello) plus a **BpmnError** boundary event
- **Script tasks** — external JavaScript resource and inline scripts
- **External task** worker subscribed to the `sayHelloTopic`
- **Typed process variable** (`TokenVariable`) with a custom JSON deserializer

The application embeds the CIB seven engine, the CIB-7 webclient and the Camunda REST API, exposes Actuator
and OpenAPI/Swagger endpoints, authenticates against **OpenLDAP** and persists to an in-memory **H2**
database. It ships a Helm chart (incl. a local LDAP subchart) and Kubernetes manifests for deployment.

- [Architecture](#architecture)
- [Process](#process)
- [Description](#description)
- [Prerequisites](#prerequisites)
- [Build](#build)
- [Kubernetes](#kubernetes)
- [Sandbox](#sandbox)

## Architecture

```mermaid
graph LR
    Client(["💻 Client"])

    subgraph App ["workflow-cib7-hello-world · Spring Boot :8080"]
        REST["REST API\n/restapi/*"]
        Webclient["CIB-7 Webclient\n/webapp"]
        Cockpit["Camunda Cockpit\n/camunda"]
        Docs["OpenAPI / Swagger UI\n/swagger/*"]
        Engine["CIB seven BPM Engine\n(Camunda 7 successor)"]
        Worker["External Task Worker\nsayHelloTopic"]
    end

    subgraph External ["External Services"]
        LDAP[("OpenLDAP\n:389")]
        ApiFirst["apifirst-server-jpa\n:8082"]
        LDAPUI["LDAP Browser (dev)\ndnknth/ldap-ui :5000"]
    end

    H2[("H2 In-Memory\njdbc:h2:mem:workflow-hello-world")]

    Client -->|"REST"| REST
    Client -->|"browser"| Webclient
    Client -->|"browser"| Cockpit
    Client -->|"browser"| Docs
    Client -->|"browser"| LDAPUI
    REST --> Engine
    Webclient --> Engine
    Cockpit --> Engine
    Worker -->|"poll / complete\n/engine-rest"| Engine
    Engine <--> H2
    Engine -->|"Java delegate\nCustomerApi"| ApiFirst
    Webclient -->|"LDAP auth"| LDAP
    Cockpit -->|"LDAP auth"| LDAP
    Engine -->|"identity"| LDAP
    LDAPUI -->|"browse"| LDAP
```

## Process

The BPMN process `hello-world-process` (`src/main/resources/process.bpmn`) is started via
`POST /restapi/workflow` with an `input` variable. It validates the input and branches on its value (`eder`,
`pumukel`, default), sets a user variable via inline scripts, runs an external task, waits for the user task
`say-hello` and finally invokes the say-hello delegate — which calls the `apifirst-server-jpa` REST API and can
raise a `BpmnError` caught by a boundary event.

![Hello World Process](docs/process.diagram.svg)

## Description

### URLS

Use 8080 when started locally or 30080 in Kubernetes

- Camunda Cockpit: 
  - http://localhost:8080/camunda/app/welcome/default/#!/welcome
  - http://localhost:30080/camunda/app/welcome/default/#!/welcome
- CIB-7 Cockpit: 
  - http://localhost:8080/webapp
  - http://localhost:30080/webapp
- Actuator: 
  - http://localhost:8080/actuator
  - http://localhost:30080/actuator
- Openapi:
  - http://localhost:8080/swagger/v3/api-docs
  - http://localhost:8080/swagger/v3/api-docs.yaml
  
  - http://localhost:8080/swagger/v3/api-docs/camunda-engine-rest-api
  - http://localhost:8080/swagger/v3/api-docs/camunda-engine-rest-api.yaml
  
  - http://localhost:8080/swagger/v3/api-docs/actuator
  - http://localhost:8080/swagger/v3/api-docs/actuator.yaml
  
  - http://localhost:8080/swagger/v3/api-docs/restapi
  - http://localhost:8080/swagger/v3/api-docs/restapi.yaml
  
  - http://localhost:8080/swagger-ui/index.html
  
- H2 Console: http://localhost:8080/h2-console (in the connection jdbc url use: jdbc:h2:mem:workflow-hello-world)
- Rest Api:
  - http://localhost:8080/restapi/camunda or http://localhost:30080/restapi/camunda
  - http://localhost:8080/restapi/ping or http://localhost:30080/restapi/ping
  - http://localhost:8080/restapi/workflow or http://localhost:30080/restapi/workflow
- LDAP Browser (dev): http://localhost:5000

### OpenAPI generation (Maven)

The Maven build starts the application and writes the OpenAPI specs to `target/openapi/`:

- `openapi-restapi.json` (Springdoc group `restapi`)
- `openapi-camunda-engine-rest-api.json` (Springdoc group `camunda-engine-rest-api`, 306 paths)

The server URL written into both specs defaults to `http://localhost:8080` and can be overridden:

```bash
./mvnw verify -DskipTests -Dskip.docker.build=true -Dopenapi.server.url=http://localhost:30080
```

The specs are attached as Maven artifacts in the `verify` phase and are therefore published with
`mvn deploy` (GitHub Packages):

- `ch.bpm.workflow.cib7:workflow-cib7-hello-world:<version>:json:openapi-restapi`
- `ch.bpm.workflow.cib7:workflow-cib7-hello-world:<version>:json:openapi-camunda-engine-rest-api`

With `-Dskip.start.stop.springboot=true` app start, generation and attachment are skipped.

### Accessing Services

#### LDAP Database

- URL: `ldap://localhost:389` (local) or `ldap://localhost:30389` (Kubernetes NodePort)
- User: cn=admin,dc=example,dc=ch
- Password: password

#### LDAP Browser (dev)

[`dnknth/ldap-ui`](https://github.com/dnknth/ldap-ui) runs as part of the dev `compose.yaml`:

- URL: http://localhost:5000
- Login (user id = LDAP `uid`):
  - Admin — userid: `camunda-admin`, password: `camunda-admin-password`
  - User — userid: `user01`, password: `user01-password`

#### IntelliJ HTTP Client

The `httprequest/` folder contains IntelliJ HTTP request files for manual testing:

|      File       |                Coverage                |
|-----------------|----------------------------------------|
| `rest.http`     | REST API (`ping`/`camunda`/`workflow`) |
| `camunda.http`  | Camunda engine REST API                |
| `actuator.http` | Actuator/health endpoints              |
| `apifirst.http` | apifirst-server-jpa endpoints          |

Requests include W3C trace context via `httprequest/scripts/traceparent.js` (`traceparent` and
`baggage: testBaggage=workflow-cib7-hello-world` headers). Environments (`host`, `context`,
credentials) are configured in `httprequest/http-client.env.json`; select `local` or `k8s`.

### Servers

- local: localhost, database on h2 locally


## Prerequisites

- Java 25
- CIB seven 2.2.0 (Camunda 7 successor)
- Spring Boot 4.1.1
- Maven Wrapper (included, Maven 3.9.16)
- `~/.m2/settings.xml` is set
  up [Help](https://swp-confluence.atlassian.net/wiki/spaces/SWPIT/pages/411173348/How+to+Install+and+setup+maven#Setting-up-the-maven-settings)
- The `NOTUSED` run configs in `.run/` read passwords from `src/main/conf/`. To use them, rename
  `changeme-local.conf` → `local.conf` and `changeme-ci.conf` → `ci.conf` and fill in the LDAP password
  (`ldap.password`) and the engine DB password (`camunda.db.password`). The default `Application` run config uses
  the `local` profile and needs no env file.

## Build

| Usage         | Action                                                                   |
|---------------|--------------------------------------------------------------------------|
| Clean project | ./mvnw clean                                                             |
| Build project | ./mvnw package -Dskip.docker.build=true -Dskip.start.stop.springboot=true |
| Test project  | ./mvnw test                                                              |

Without the skip flags, `package`/`install` also builds the Docker image (`skip.docker.build=false`) and
starts/stops the Spring Boot app for its integration checks (`skip.start.stop.springboot=false`).

## Kubernetes

Deployment is done exclusively via Helm — the project has no raw Kubernetes manifests (`target/k8s/`). The
build packages the Helm charts (incl. the LDAP subchart) into `target/helm/repo`.

### Deployment with Helm

To run maven filtering and package the Helm charts:
```bash
./mvnw clean install -DskipTests -Dskip.docker.build=true -Dskip.start.stop.springboot=true
```

The chart is deployed into the `workflow-cib7-hello-world` namespace (not `default`).

Go to the directory where the tgz file has been created after `./mvnw install`
```powershell
cd target/helm/repo
```

unpack
```powershell
$file = Get-ChildItem -Filter workflow-cib7-hello-world-chart-*.tgz | Select-Object -First 1
tar -xvf $file.Name
```

install
```powershell
$APPLICATION_NAME = Get-ChildItem -Directory | Where-Object { $_.LastWriteTime -ge $file.LastWriteTime } | Select-Object -ExpandProperty Name
helm upgrade --install $APPLICATION_NAME ./$APPLICATION_NAME --namespace workflow-cib7-hello-world --create-namespace --wait --timeout 5m --debug
```

show logs and show event
```powershell
kubectl get pods -n workflow-cib7-hello-world
```
replace $POD with pods from the command above
```powershell
kubectl logs $POD -n workflow-cib7-hello-world --all-containers
```

Show Details and Event

$POD_NAME can be: workflow-cib7-hello-world-ldap, workflow-cib7-hello-world
```powershell
kubectl describe pod $POD_NAME -n workflow-cib7-hello-world
```

Show Endpoints
```powershell
kubectl get endpoints -n workflow-cib7-hello-world
```

uninstall
```powershell
helm uninstall $APPLICATION_NAME --namespace workflow-cib7-hello-world
```

delete all
```powershell
kubectl delete all --all -n workflow-cib7-hello-world
```

create busybox sidecar
```powershell
kubectl run busybox-test --rm -it --image=busybox:1.36 --namespace=workflow-cib7-hello-world --command -- sh
```

You can use the actuator rest call to verify via port 30080

## Sandbox

Entwicklung in einer isolierten Docker-Sandbox via [opencode-sandbox-kit](https://codeberg.org/dboeckli/opencode-sandbox-kit).
Voraussetzungen: `sbx` CLI, Secrets (`sbx secret set github` + `sbx secret set github-maven`), IntelliJ-MCP-Registrierung
(`sbx mcp add idea --url http://localhost:64342/stream --skip-ssrf-check`).

```powershell
sbx run docker.io/domboeckli/sbx-opencode:latest `
    --skills=off `
    --static-mcp idea,k8s,docker `
    . `
    "C:\development\maven-repo:ro"
```

## Credits

Many thanks to **John Thompson** ([@springframeworkguru](https://github.com/springframeworkguru), [springframework.guru](https://springframework.guru))
for his excellent Spring Framework / Spring Boot courses on Udemy.