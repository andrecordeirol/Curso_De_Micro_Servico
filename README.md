# Sistema de Microsserviços HR

Este projeto é uma arquitetura de microsserviços para gestão de RH, atualizada na branch `force_update` para Java 21, Spring Boot 3.5.16 e Spring Cloud 2025.0.3, com suporte completo a Docker Compose.

## Tecnologias utilizadas

- Java 21 LTS
- Spring Boot 3.5.16 e Spring Cloud 2025.0.3
- Spring Cloud Gateway Server WebMVC (no lugar do Netflix Zuul)
- Spring Security 6 com JWT e OAuth2 Resource Server (no lugar do spring-cloud-starter-oauth2)
- Resilience4j e Spring Cloud LoadBalancer (no lugar do Hystrix e Ribbon)
- Netflix Eureka Server e Spring Cloud Config Server
- PostgreSQL 16 (nos containers Docker) e H2 (nos testes)

## Serviços do Docker Compose

O arquivo `docker-compose.yml` sobe 9 serviços na rede `hr-net`. Não há servidores duplicados: são os 7 microsserviços da aplicação e 2 bancos PostgreSQL independentes (um banco para o `hr-worker` e outro para o `hr-user`).

- `hr-worker-pg12` (porta 5432): banco PostgreSQL `db_hr_worker` usado pelo `hr-worker`
- `hr-user-pg12` (porta 5433): banco PostgreSQL `db_hr_user` usado pelo `hr-user`
- `hr-config-server` (porta 8888): servidor de configurações conectado ao repositório Git `ms-course-configs`
- `hr-eureka-server` (porta 8761): servidor de registro e descoberta de serviços
- `hr-worker`: serviço de cadastro de trabalhadores
- `hr-user`: serviço de cadastro de usuários e perfis de acesso
- `hr-payroll`: serviço de cálculo de pagamentos com OpenFeign e Resilience4j
- `hr-oauth`: serviço de autenticação e emissão de tokens JWT (`POST /oauth/token`)
- `hr-api-gateway` (porta 8765): gateway principal com validação JWT e controle de acesso

As tabelas e registros iniciais dos bancos PostgreSQL são criados automaticamente pelos scripts `docker/init-worker.sql` e `docker/init-user.sql`.

## Como rodar com Docker Compose

### 1. Configurar o token do GitHub

O `hr-config-server` lê configurações sensíveis (como `jwt.secret`, credenciais OAuth e senhas do banco) de um repositório privado (`ms-course-configs`). Mantenha esse repositório privado e gere um Personal Access Token no GitHub com permissão de leitura (`Contents: Read-only`).

Copie o arquivo de exemplo para criar o `.env`:

```bash
cp .env.example .env
```

Depois, edite o `.env` com seu usuário e token do GitHub:

```env
GITHUB_USER=andrecordeirol
GITHUB_PASS=seu_token_aqui
POSTGRES_PASSWORD=1234567
SPRING_PROFILES_ACTIVE=prod
```

O arquivo `.env` já está no `.gitignore` para não ser enviado ao repositório.

### 2. Remover containers antigos (se necessário)

Caso você tenha criado containers manualmente antes com `docker run` (como `hr-worker-pg12`, `hr-user-pg12` ou versões `:v1`), remova esses containers antigos para evitar conflito de nomes:

```bash
docker rm -f hr-worker-pg12 hr-user-pg12
docker container prune
```

Lembre-se também de parar qualquer serviço que esteja rodando pelo IntelliJ antes de subir pelo Docker, para liberar as portas 8888, 8761 e 8765.

### 3. Subir os containers

Os `Dockerfile`s já compilam os arquivos `.jar` dentro do próprio build do Docker:

```bash
docker compose up --build -d
```

Para acompanhar o status e os logs:

```bash
docker compose ps
docker compose logs -f
```

Para encerrar os containers:

```bash
docker compose down
```

## Endpoints principais

- API Gateway: `http://localhost:8765`
- Eureka Dashboard: `http://localhost:8761`
- Config Server Health: `http://localhost:8888/actuator/health`

Rotas expostas no Gateway (`http://localhost:8765`):

- `POST /hr-oauth/oauth/token`: geração do token JWT (pública, com Basic Auth do client e `grant_type=password`)
- `GET /hr-worker/**`: consulta de trabalhadores (exige `ROLE_OPERATOR` ou `ROLE_ADMIN`)
- `/hr-payroll/**`: cálculo de pagamentos (exige `ROLE_ADMIN`)
- `/hr-user/**`: consulta de usuários (exige `ROLE_ADMIN`)
- `/actuator/**`: monitoramento (exige `ROLE_ADMIN`)

## Executando os testes locais

Cada módulo possui testes independentes usando o perfil `test` e banco H2 em memória:

```bash
for svc in hr-config-server hr-eureka-server hr-worker hr-user hr-payroll hr-oauth hr-api-gateway-zuul; do
  mvn -f "$svc/pom.xml" clean test || exit 1
done
```
