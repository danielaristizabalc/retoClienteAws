# Guía de la infraestructura Terraform

Este documento explica, recurso por recurso, la infraestructura definida en [main.tf](main.tf) y cómo se conectan entre sí las piezas del despliegue.

La meta de esta implementación es exponer la aplicación Spring WebFlux por internet, protegerla con Cognito, enrutar el tráfico con API Gateway HTTP API, enviar las peticiones a un ALB y desde allí a una instancia EC2 que ejecuta el contenedor de la aplicación.

## Flujo general de la solución

1. El cliente se autentica en Cognito y obtiene un `id_token`.
2. El cliente llama a API Gateway con el header `Authorization: Bearer <id_token>`.
3. API Gateway valida el token con el authorizer JWT.
4. API Gateway reenvía la petición al ALB.
5. El ALB entrega la petición a la instancia EC2.
6. La aplicación Spring procesa la ruta `/gestor/...`.
7. Los logs se registran en CloudWatch y en S3 según el componente.

## Bloque Terraform inicial

### `terraform` y `provider`

Se fija el provider `hashicorp/aws` en la versión `6.36.0` y la región `us-east-1`.

Esto hace reproducible el despliegue y evita cambios inesperados por una versión distinta del provider.

## Observabilidad

### `aws_cloudwatch_log_group.clientes_app`

Grupo de logs para la aplicación ejecutándose en EC2.

- Nombre: `/ec2/clientes-app`
- Retención: 7 días

La instancia usa este log group para enviar la salida del contenedor con el driver `awslogs`.

### `aws_cloudwatch_log_group.clientes_api_gateway`

Grupo de logs para API Gateway.

- Nombre: `/aws/apigateway/clientes-api`
- Retención: 7 días

Aquí se registran datos útiles para depuración:

- `requestId`
- `sourceIp`
- `requestTime`
- `httpMethod`
- `routeKey`
- `status`
- `protocol`
- `responseLength`
- `integrationError`

## Datos de entorno

### `data.aws_caller_identity.current`

Obtiene el `account_id` actual de AWS.

Se usa para construir nombres únicos en recursos como:

- el bucket de logs de ALB
- el dominio de Cognito

### `data.aws_vpc.default`

Selecciona la VPC por defecto de la cuenta.

### `data.aws_subnets.default`

Selecciona las subnets asociadas a la VPC por defecto.

Se usan para ubicar el ALB en subnets públicas.

## Seguridad de red

### `aws_security_group.securityGroup`

Security group de la instancia EC2.

Permite:

- tráfico HTTP entrante en el puerto 80 desde el ALB
- tráfico HTTP entrante desde internet, si se necesita validar directamente la instancia
- acceso SSH en el puerto 22
- salida hacia internet

El flujo principal esperado es ALB -> EC2 por puerto 80.

### `aws_security_group.alb_security_group`

Security group del Application Load Balancer.

Permite HTTP entrante por el puerto 80 desde internet.

## Logs del ALB en S3

### `aws_s3_bucket.alb_logs`

Bucket donde se guardan los access logs del ALB.

El nombre incluye el `account_id` para evitar colisiones.

### `aws_s3_bucket_ownership_controls.alb_logs`

Configura la propiedad de los objetos del bucket para que el delivery de logs funcione correctamente.

### `aws_s3_bucket_acl.alb_logs`

Define la ACL como `private`.

### `aws_s3_bucket_public_access_block.alb_logs`

Bloquea acceso público al bucket.

Esto es importante porque los logs no deben exponerse públicamente.

### `aws_s3_bucket_versioning.alb_logs`

Activa versionado en el bucket.

No es estrictamente necesario para los logs, pero aporta trazabilidad adicional.

### `data.aws_iam_policy_document.alb_logs`

Define la política que autoriza a ELB a escribir logs en el bucket.

Incluye dos permisos clave:

- `s3:GetBucketAcl`
- `s3:PutObject` y `s3:PutObjectAcl`

### `aws_s3_bucket_policy.alb_logs`

Aplica la política anterior al bucket.

Sin esta política el ALB no puede entregar logs a S3.

## IAM para EC2

### `data.aws_iam_policy_document.ec2_assume_role`

Define quién puede asumir el rol: el servicio EC2.

### `aws_iam_role.ec2_role`

Rol de IAM adjuntado a la instancia EC2.

### `data.aws_iam_policy_document.ec2_cloudwatch_logs`

Permite que la instancia cree streams y publique eventos en CloudWatch Logs.

### `aws_iam_policy.ec2_cloudwatch_logs`

Política concreta generada desde el documento anterior.

### `aws_iam_role_policy_attachment.ec2_cloudwatch_logs`

Adjunta la política al rol de EC2.

### `aws_iam_instance_profile.ec2_profile`

Instance profile usado por la EC2 para heredar el rol de IAM.

## Conexión SSH

### `aws_key_pair.keypair`

Registra en AWS la clave pública local para poder acceder por SSH a la instancia si hace falta depurar.

## Cognito

### Variables `cognito_test_user_email` y `cognito_test_user_password`

Permiten crear un usuario de prueba desde Terraform.

Esto evita tener que crear el usuario manualmente en consola.

### `aws_cognito_user_pool.clientes_pool`

Es el directorio de usuarios que autentica a los clientes de la aplicación.

Características relevantes:

- login por email
- verificación automática de email
- política de contraseña mínima

### `aws_cognito_user_pool_client.clientes_client`

Es el cliente OAuth/OIDC que la aplicación usa para autenticar usuarios.

Puntos importantes:

- `generate_secret = false` porque se usa desde navegador/Postman y no se quiere un secreto de cliente
- `allowed_oauth_flows = ["code"]` habilita el flujo Authorization Code
- `allowed_oauth_scopes = ["openid", "email", "profile"]`
- `callback_urls` y `logout_urls` definen los redirects del Hosted UI
- `supported_identity_providers = ["COGNITO"]`

### `aws_cognito_user_pool_domain.clientes_domain`

Define el dominio Hosted UI de Cognito.

Ese dominio se usa cuando se autentica por URL.

### `aws_cognito_user.clientes_test_user`

Crea el usuario de prueba dentro del pool.

Se usa `message_action = "SUPPRESS"` para evitar envíos de correo durante el aprovisionamiento.

## API Gateway HTTP API

### `aws_apigatewayv2_api.clientes_api`

API pública que recibe las solicitudes externas.

Se eligió `protocol_type = "HTTP"` porque es más simple y económico que una REST API clásica.

### `aws_apigatewayv2_integration.clientes_integration`

Integra API Gateway con el ALB.

Configuración clave:

- `integration_type = "HTTP_PROXY"`
- `integration_method = "ANY"`
- `integration_uri = "http://${aws_lb.clientes_alb.dns_name}"`

#### Por qué existe `request_parameters`

El mapeo:

```hcl
request_parameters = {
  "overwrite:path" = "$request.path"
}
```

hace que API Gateway reenvíe al backend el path real de la petición.

Esto fue importante porque el backend de Spring expone rutas bajo `/gestor`, y sin este ajuste la petición podía llegar al ALB con un path distinto, provocando 404.

### `aws_apigatewayv2_authorizer.clientes_jwt`

Authorizer JWT que valida el token emitido por Cognito.

Usa:

- `identity_sources = ["$request.header.Authorization"]`
- `audience = [aws_cognito_user_pool_client.clientes_client.id]`
- `issuer = https://cognito-idp.us-east-1.amazonaws.com/<user_pool_id>`

Esto hace que API Gateway rechace cualquier token que no pertenezca a ese pool/client.

### `aws_apigatewayv2_route.get_clientes`

Ruta `GET /gestor/clientes`.

Se protege con JWT y se conecta a la integración del ALB.

### `aws_apigatewayv2_route.post_clientes`

Ruta `POST /gestor/clientes`.

Comparte la misma integración y el mismo authorizer.

### `aws_apigatewayv2_route.health_clientes`

Ruta `GET /gestor/health`.

Sirve para healthcheck y validación rápida del flujo extremo a extremo.

### `aws_apigatewayv2_stage.clientes_stage`

Stage `\$default` con `auto_deploy = true`.

Esto significa que cualquier cambio en rutas o integración se publica automáticamente.

Además, habilita access logs hacia CloudWatch.

## ALB

### `aws_lb.clientes_alb`

Application Load Balancer público que recibe tráfico HTTP desde API Gateway o desde un navegador.

Configuración relevante:

- `internal = false`
- `load_balancer_type = "application"`
- usa el security group del ALB
- se despliega en las subnets de la VPC por defecto

#### `access_logs`

Los logs del ALB se envían al bucket S3 configurado previamente.

Esto permite validar qué path recibió realmente el balanceador.

## Target group

### `aws_lb_target_group.clientes_target_group`

Grupo de destino hacia donde el ALB envía el tráfico.

Aquí se define el comportamiento de salud:

- `health_check.path = "/gestor/health"`
- `matcher = "200-399"`

Ese health check confirma que la aplicación responde correctamente bajo su base path real.

### `aws_lb_target_group_attachment.clientes_attachment`

Registra la EC2 como destino del target group.

Sin este attachment el ALB no tendría a dónde reenviar el tráfico.

## Listener del ALB

### `aws_lb_listener.clientes_listener`

Escucha tráfico HTTP en el puerto 80 y lo envía al target group.

Es el punto de entrada del ALB para el tráfico de capa 7.

## Instancia EC2

### `aws_instance.ec2`

Instancia que ejecuta el contenedor Docker con la aplicación.

Elementos importantes:

- `user_data = file("user_data.sh")` inicializa el host
- usa el `iam_instance_profile` para publicar logs en CloudWatch
- asocia IP pública para permitir pruebas directas

La EC2 es el backend final que responde la petición HTTP.

## Salidas

### `public_ip`

IP pública de la instancia EC2.

### `load_balancer_dns`

DNS público del ALB.

### `cognito_user_pool_id`

Identificador del User Pool de Cognito.

### `cognito_user_pool_client_id`

Client ID usado por el authorizer y por el flujo OAuth.

### `cognito_domain`

Dominio Hosted UI de Cognito.

### `cognito_issuer`

Issuer que valida API Gateway para el JWT authorizer.

### `cognito_test_user`

Username del usuario de prueba creado por Terraform.

## Qué problema resolvió el ajuste de `overwrite:path`

El backend de Spring publica sus endpoints bajo `/gestor`.

Antes del ajuste, API Gateway podía reenviar la petición al ALB sin conservar ese path de forma confiable, y el ALB terminaba registrando solicitudes que no coincidían con las rutas esperadas por la aplicación.

Con el mapeo explícito:

```hcl
"overwrite:path" = "$request.path"
```

API Gateway manda el path exacto al backend, y el ALB ya registra la ruta real consumida.

## Orden recomendado para levantar la infraestructura

1. Configurar variables en `terraform.tfvars`.
2. Ejecutar `terraform init`.
3. Ejecutar `terraform validate`.
4. Ejecutar `terraform plan`.
5. Ejecutar `terraform apply`.

## Validaciones útiles

### ALB directo

Probar el endpoint directo del ALB:

- `GET /gestor/health`

### API Gateway

Probar:

- `GET /gestor/health`
- `GET /gestor/clientes`
- `POST /gestor/clientes`

siempre con `Authorization: Bearer <id_token>`.

### Logs

Revisar:

- CloudWatch para API Gateway
- CloudWatch para la app en EC2
- S3 para logs de ALB

### Alarmas de CloudWatch

La infraestructura crea dos alarmas mínimas:

- `clientes-ec2-cpu-high`: alerta cuando la CPU de la instancia EC2 se mantiene por encima del umbral configurado.
- `clientes-alb-unhealthy-hosts`: alerta cuando el target group del ALB reporta una instancia no saludable.

Para validarlas en AWS, la forma más directa es provocar la condición que cada alarma monitorea:

1. Para `clientes-ec2-cpu-high`, generar carga sostenida sobre la instancia EC2 hasta superar el umbral de CPU.
2. Para `clientes-alb-unhealthy-hosts`, detener el contenedor de la aplicación o dejar que falle el health check para que el target group marque el host como no saludable.

Después de provocar la condición, revisar en CloudWatch que la alarma cambie a estado `ALARM` y, si luego se corrige la causa, a estado `OK`.

## Observación importante

Si cambias el base path de la aplicación Spring, también debes revisar:

- las rutas `aws_apigatewayv2_route`
- el `health_check` del target group
- las pruebas manuales contra ALB y API Gateway

La infraestructura está acoplada al path `/gestor` porque ese es el prefijo que expone la app.