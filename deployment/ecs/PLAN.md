# Plan de despliegue ECR + ECS

## Objetivo

Tener una alternativa completa al stack EC2, pero con el mismo alcance funcional:

- autenticación con Cognito
- exposición por API Gateway
- balanceo con ALB
- backend corriendo en ECS/Fargate
- configuración por Parameter Store y Secrets Manager
- logs en CloudWatch

## Fases

### 1. Crear el repositorio ECR

Terraform crea el repositorio donde se publica la imagen Docker del backend.

### 2. Crear la base de despliegue

Terraform provisiona:

- VPC/subnets existentes de la cuenta
- security groups
- S3 para logs del ALB
- CloudWatch log groups

### 3. Crear la autenticación y exposición

Terraform provisiona:

- Cognito user pool
- Cognito user pool client
- Cognito domain
- usuario de prueba
- API Gateway HTTP API
- JWT authorizer
- rutas `/gestor/clientes` y `/gestor/health`

### 4. Provisionar ECS

Terraform crea:

- ECS cluster
- task definition Fargate
- ECS service
- target group del ALB

### 5. Inyectar configuración

La tarea ECS consume:

- parámetros de Parameter Store para la conexión a BD
- un secreto de Secrets Manager para la contraseña

### 6. Publicar la imagen

Desde la máquina local o una pipeline, se construye la imagen y se sube a ECR.

### 7. Validar

Se revisa que:

- la tarea ECS quede en `RUNNING`
- el target group quede saludable
- `GET /gestor/health` responda `200`
- los logs aparezcan en CloudWatch

## Resultado esperado

- La imagen vive en ECR.
- ECS ejecuta el contenedor.
- API Gateway sigue siendo la entrada pública.
- ALB enruta al servicio ECS.
- Cognito protege las rutas.
- La configuración se consume desde AWS y no desde valores quemados en el contenedor.

## Ejecución

### 1. Preparar variables

Crear `terraform.tfvars` a partir de [terraform.tfvars.example](terraform.tfvars.example) y completar:

- `cognito_test_user_email`
- `cognito_test_user_password`

### 2. Aprovisionar infraestructura

```bash
terraform -chdir=deployment/ecs init
terraform -chdir=deployment/ecs plan
terraform -chdir=deployment/ecs apply
```

### 3. Obtener la URL del repositorio

```bash
terraform -chdir=deployment/ecs output ecr_repository_url
```

### 4. Construir y publicar la imagen

```bash
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin <ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com
docker build -f deployment/Dockerfile -t cliente-api:latest .
docker tag cliente-api:latest <ECR_REPOSITORY_URL>:latest
docker push <ECR_REPOSITORY_URL>:latest
```

### 5. Validar

```bash
terraform -chdir=deployment/ecs output api_gateway_url
curl http://<ALB_DNS>/gestor/health
```

Validaciones esperadas:

- la task ECS queda en `RUNNING`
- el target group queda `healthy`
- `GET /gestor/health` responde `200`
- aparecen logs en CloudWatch