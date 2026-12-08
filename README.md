# Loja Abadás - Backend

API REST em Java/Spring Boot para uma loja de abadás e camisas personalizadas. O backend cobre catálogo, carrinho, cadastro e autenticação de usuários, editor de artes, pedidos, pagamentos PIX e administração.

## Tecnologias

- Java
- Spring Boot 4.2
- Spring Web, Data JPA, Security e Validation
- H2 por padrão; PostgreSQL suportado
- JWT
- SpringDoc OpenAPI/Swagger
- Lombok
- Maven
- Docker

## Funcionalidades

- Cadastro, login, recuperação e redefinição de senha
- Catálogo público de produtos e configurações do editor
- Carrinho associado ao usuário autenticado
- Personalização de artes por área, texto e arquivo
- Criação e acompanhamento de pedidos
- Geração de cobrança PIX em formato copia e cola
- Webhook seguro para confirmação de pagamentos
- Fluxo administrativo de produtos, pedidos, artes, estornos e relatórios
- Exportação de relatório de vendas em CSV
- Inicialização automática do administrador e de produtos de exemplo

## Estrutura

```text
src/main/java/br/com/lojaabadas
├── config/       Configurações, propriedades e dados iniciais
├── dto/          Objetos de entrada e saída da API
├── model/        Entidades JPA e enums
├── pix/          Contrato e implementação do PIX por chave
├── repo/         Repositórios JPA
├── security/     JWT e filtro de autenticação
├── service/      Regras de negócio
└── web/          Controllers REST e tratamento de erros
```

## Requisitos

- JDK compatível com `java.version` definido no `pom.xml`
- Maven 3.9 ou superior
- Docker, opcionalmente, para execução em container

No estado atual do projeto, o `pom.xml` declara Java 26. O `Dockerfile` usa imagens Java 21; essas versões precisam ser alinhadas antes da construção do container.

## Executando localmente

Na raiz do projeto:

```powershell
mvn spring-boot:run
```

A API estará disponível em `http://localhost:8080`.

## Documentação da API

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Banco de dados

Por padrão, o projeto utiliza H2 em arquivo, salvo em `./data/loja.mv.db`.

Para usar PostgreSQL:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/loja"
$env:DB_USER="loja"
$env:DB_PASSWORD="loja"
```

Em seguida, execute a aplicação. O JPA está configurado com `ddl-auto: update`.

## Configuração

Principais variáveis de ambiente:

| Variável | Padrão | Descrição |
|---|---|---|
| `DB_URL` | H2 local | URL JDBC do banco |
| `DB_USER` | `sa` | Usuário do banco |
| `DB_PASSWORD` | vazio | Senha do banco |
| `CORS_ORIGENS` | `http://localhost:4200` | Origens CORS separadas por vírgula |
| `UPLOADS_DIR` | `./uploads` | Diretório dos arquivos enviados |
| `JWT_SECRET` | segredo de desenvolvimento | Chave JWT; use um valor aleatório forte em produção |
| `ADMIN_EMAIL` | `admin@loja.local` | E-mail do administrador inicial |
| `ADMIN_SENHA` | `admin12345` | Senha do administrador inicial |
| `PIX_CHAVE` | `+5511966252883` | Chave PIX de celular |
| `PIX_NOME` | `LOJA DE ABADAS` | Nome do recebedor no BR Code |
| `PIX_CIDADE` | `SAO PAULO` | Cidade do recebedor no BR Code |
| `PIX_WEBHOOK_SECRET` | vazio | Segredo compartilhado do webhook |

Troque o segredo JWT, os dados do administrador e o segredo do webhook antes de publicar o projeto.

## PIX

A implementação atual gera um PIX estático por chave e considera a confirmação manual. Para receber pagamentos em produção, configure `PIX_WEBHOOK_SECRET` e um PSP capaz de chamar:

```text
POST /api/webhooks/pix
X-Webhook-Secret: <segredo-configurado>
```

Sem o segredo configurado, o webhook rejeita todas as notificações. Estornos automáticos não são suportados pela implementação de chave estática.

## Principais endpoints

| Grupo | Rotas |
|---|---|
| Autenticação | `/api/auth/cadastro`, `/api/auth/login`, `/api/auth/recuperar-senha`, `/api/auth/redefinir-senha` |
| Catálogo | `/api/produtos/**`, `/api/config/**` |
| Carrinho | `/api/carrinho/**` |
| Artes | `/api/artes/**`, `/api/arquivos/**` |
| Pedidos | `/api/pedidos/**` |
| Administração | `/api/admin/**` |
| Webhook PIX | `/api/webhooks/pix` |

Os endpoints privados exigem um token JWT no cabeçalho `Authorization: Bearer <token>`. Os endpoints administrativos exigem papel `ADMIN`.

## Testes

Execute todos os testes:

```powershell
mvn test
```

Os testes existentes cobrem regras de status, geração e validação da chave PIX e o serviço de PIX.

## Build

Gerar o executável:

```powershell
mvn clean package
```

O JAR será criado em `target/loja-abadas-1.0.0.jar`.

## Docker

Antes de executar a versão em container, alinhe a versão Java do `Dockerfile` com `pom.xml`.

Após o alinhamento:

```powershell
docker build -t loja-abadas-backend .
docker run --rm -p 8080:8080 loja-abadas-backend
```
