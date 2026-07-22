# Infraestructura ECR + ECS

Este directorio contiene un stack autosuficiente para el backend basado en ECR + ECS.

No depende de [deployment/infra](../infra) para Cognito, API Gateway, ALB, SSM ni Secrets Manager.

## Qué hace

1. Crea un repositorio en ECR para publicar la imagen Docker del API.
2. Provisiona un cluster ECS con Fargate.
3. Despliega el contenedor del API usando la imagen publicada en ECR.
4. Conecta la tarea ECS a su propio ALB y enruta las rutas `/gestor/*`.
5. Crea y consume su propia configuración en Parameter Store y Secrets Manager.
6. Mantiene el registro de logs en CloudWatch.

## Recursos principales

### ECR

`aws_ecr_repository.clientes_api`

Repositorio donde se publica la imagen del backend.

### ECS

`aws_ecs_cluster.clientes`

Cluster que hospeda las tareas Fargate.

`aws_ecs_task_definition.clientes`

Define el contenedor, el puerto, la imagen, los logs y las variables que llegan desde AWS.

`aws_ecs_service.clientes`

Mantiene viva la cantidad deseada de tareas y las registra en el target group del ALB.

### ALB

`aws_lb_target_group.clientes_ecs`

Recibe tráfico HTTP para el servicio ECS.

`aws_lb.clientes_alb` y `aws_lb_listener.clientes_listener`

Reciben tráfico HTTP y lo entregan al target group del servicio.

### Cognito

`aws_cognito_user_pool.clientes_pool`

`aws_cognito_user_pool_client.clientes_client`

`aws_cognito_user_pool_domain.clientes_domain`

`aws_cognito_user.clientes_test_user`

Autenticación completa para la API.

### API Gateway

`aws_apigatewayv2_api.clientes_api`

`aws_apigatewayv2_integration.clientes_integration`

`aws_apigatewayv2_authorizer.clientes_jwt`

`aws_apigatewayv2_route.*`

`aws_apigatewayv2_stage.clientes_stage`

Expone las rutas `/gestor/clientes` y `/gestor/health`.

### Parameter Store y Secrets Manager

`aws_ssm_parameter.*`

`aws_secretsmanager_secret.*`

`aws_secretsmanager_secret_version.base_datos_clave`

Guardan la configuración de base de datos que consume la tarea ECS.

### IAM

`aws_iam_role.ecs_task_execution_role`

Rol usado por ECS para ejecutar la tarea, bajar la imagen y leer secretos/parametros.

### Logs

`aws_cloudwatch_log_group.clientes_ecs`

Log group donde se escriben los logs del contenedor.

## Variables que debes completar

- `cognito_test_user_email`
- `cognito_test_user_password`

El resto de la configuración tiene valores por defecto en esta misma carpeta.

## Como usar el archivo de variables

1. Copia [terraform.tfvars.example](terraform.tfvars.example) a `terraform.tfvars`.
2. Ajusta el email y la contraseña del usuario de prueba de Cognito.
3. Si cambias el nombre del repositorio o el tag de la imagen, ajusta tambien el comando de `docker tag` y `docker push`.

## Orden recomendado de despliegue

1. Crear el archivo `terraform.tfvars` de esta carpeta con los valores reales.
3. Ejecutar `terraform init` en `deployment/ecs`.
4. Ejecutar `terraform plan` para revisar el cluster, el repositorio y la task definition.
5. Ejecutar `terraform apply`.
6. Construir y publicar la imagen Docker en ECR.
7. Esperar el reemplazo de la task ECS y validar el endpoint.

Desde la raíz del proyecto:

```bash
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin <ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com
docker build -f deployment/Dockerfile -t cliente-api:latest .
docker tag cliente-api:latest <ECR_REPOSITORY_URL>:latest
docker push <ECR_REPOSITORY_URL>:latest
```

El valor exacto de `<ECR_REPOSITORY_URL>` sale del output `ecr_repository_url`.

## Validación

1. Confirmar que la imagen llegó a ECR.
2. Confirmar que ECS levantó la task.
3. Probar `GET /gestor/health` desde el ALB o API Gateway.
4. Revisar logs en CloudWatch.

## Relación con la implementación anterior

La carpeta anterior `deployment/infra` permanece intacta como referencia y como alternativa basada en EC2.

Esta carpeta no la reemplaza; es otra implementación completa con el mismo alcance funcional, pero usando ECR + ECS.