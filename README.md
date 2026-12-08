# Bethel Report Worker

## Sobre

Serviço de processamento assíncrono do Bethel Report. Consome mensagens do RabbitMQ para enviar e-mails e gerar relatórios solicitados pelo backend.

- Envio por SMTP de e-mails de convite e ações de conta renderizados pelo Keycloak.
- Consulta dos dados do Bethel no PostgreSQL para geração de relatórios.
- Geração de relatórios em PDF ou XLSX e armazenamento no MinIO.
- Envio do relatório como anexo ao solicitante e publicação do resultado para o backend.
- Retentativas de processamento e encaminhamento de falhas definitivas às filas de mensagens rejeitadas.

## Tecnologias

- Java 21
- Spring Boot 4.1.1
- RabbitMQ
- PostgreSQL
- MinIO
- OpenPDF e Apache POI

## Pré-requisitos

- Git
- Docker com Compose v2 para execução em contêiner. Os testes com Testcontainers também usam Docker.
- RabbitMQ provisionado pelo Message Broker, PostgreSQL com as migrações do backend aplicadas e MinIO acessível.
- Servidor SMTP com autenticação e TLS implícito, normalmente na porta `465`.

## Guia de instalação

1. **Clone o repositório.**

   ```bash
   git clone https://github.com/Bethel-Report/bethel-worker.git
   cd bethel-worker
   ```

2. **Crie o arquivo de ambiente.**

   ```bash
   cp .env-example .env
   ```

   Preencha as credenciais `RABBITMQ_*` com os valores do broker e use as mesmas credenciais e o mesmo bucket do backend para PostgreSQL e MinIO. Configure `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` e `MAIL_FROM` com os dados do provedor SMTP. Ajuste a porta do exemplo para a de TLS implícito do provedor.

3. **Inicie primeiro o broker e o backend.** Os respectivos guias configuram as redes `net1` e `bethel-observability`. Aguarde a inicialização do backend para que as migrações sejam aplicadas. [Message Broker](https://github.com/Bethel-Report/message-broker) · [Backend](https://github.com/Bethel-Report/bethel-backend)
4. **No `.env`, configure a URL JDBC do contêiner.**

   ```dotenv
   DATABASE_URL=jdbc:postgresql://backend-postgres:5432/bethel-report_db
   ```

   Troque `bethel-report_db` se o backend usar outro banco. O Compose configura os endereços `rabbitmq:5672` e `http://minio:9000`.

5. **Instale as dependências na imagem e inicie o serviço.**

   ```bash
   docker compose up -d --build
   docker compose logs -f worker
   ```

## Testes

Com JDK 21 e Docker em execução para o Testcontainers, rode na raiz do repositório.

```bash
./mvnw test
```

No Windows, use `mvnw.cmd` no lugar de `mvnw`.
