# Parameter Store, Secrets Manager y ECS: alcance real de la solución

Este documento aclara hasta dónde se puede automatizar con Terraform en el estado actual del proyecto y qué cambios requiere la plataforma para cumplir el objetivo de variables externas sin valores quemados.

## Estado actual del proyecto

La infraestructura actual está montada sobre:

- EC2 como host de la aplicación
- ALB como punto de entrada HTTP
- API Gateway HTTP API delante del ALB
- Cognito para autenticación
- R2DBC para persistencia reactiva hacia RDS

Hoy no existe un clúster ECS, una definición de tarea ni un servicio ECS en el repositorio. Por eso, la integración ECS no se puede “activar” solo con una pequeña edición: primero hay que introducir esa capa de infraestructura.

## Qué sí se puede configurar desde Terraform

Terraform sí puede encargarse de estas piezas:

### 1. Parameter Store como bodega de configuración

Terraform puede crear parámetros en SSM Parameter Store para valores no sensibles, por ejemplo:

- URL del RDS
- nombre de la base de datos
- esquema
- puerto
- nombre del usuario
- flags de configuración

### 2. Secrets Manager para secretos

Terraform puede crear secretos para valores sensibles, por ejemplo:

- contraseña de la base de datos
- token de terceros
- credenciales rotadas

### 3. IAM para acceso a secretos

Terraform puede crear:

- rol de ejecución de ECS
- rol de tarea ECS
- políticas para leer SSM Parameter Store
- políticas para leer Secrets Manager

### 4. ECS/Fargate completo

Terraform puede crear la infraestructura completa de contenedores:

- ECS cluster
- task definition
- ECS service
- target group del ALB
- networking y security groups
- CloudWatch Logs para el contenedor

### 5. Inyección de variables al contenedor

Terraform puede indicar en la task definition que una variable venga de:

- `environment` para valores simples
- `secrets` para valores provenientes de Secrets Manager o Parameter Store

## Qué no resuelve Terraform por sí solo

Terraform no cambia automáticamente el comportamiento de la aplicación.

Si el código sigue leyendo valores quemados en `application.yaml`, la app continuará usando esos defaults aunque la infraestructura ya tenga SSM o Secrets Manager.

Para eliminar variables quemadas hay que cambiar también la aplicación para que consuma variables externas.

## Qué necesita cambiar en la aplicación

La aplicación ya usa una clase de propiedades tipada en:

- [PropiedadesConexion.java](../../infrastructure/driven-adapters/repositorios-r2dbc/src/main/java/co/com/pragma/r2dbc/configuracion/basededatos/PropiedadesConexion.java)

y construye la conexión en:

- [ConfiguracionConexion.java](../../infrastructure/driven-adapters/repositorios-r2dbc/src/main/java/co/com/pragma/r2dbc/configuracion/basededatos/ConfiguracionConexion.java)

Eso es bueno, porque ya existe un punto único para leer configuración externa.

Lo que todavía debe corregirse es que [application.yaml](../../applications/app-service/src/main/resources/application.yaml) tiene valores por defecto embebidos en el archivo. Esos defaults sirven para desarrollo local, pero no son la mejor forma de operar en producción si el objetivo es centralizar configuración en Parameter Store y secretos en Secrets Manager.

## Recomendación de diseño

La forma más limpia es esta:

1. Terraform crea los parámetros y secretos.
2. ECS recibe esos valores en la task definition.
3. Spring Boot los lee desde variables de entorno.
4. La clase `PropiedadesConexion` sigue siendo el mapeo tipado de configuración.

Eso respeta la separación de responsabilidades y evita meter lógica de AWS dentro del dominio o de los use cases.

## Qué conviene guardar en Parameter Store y qué en Secrets Manager

### Parameter Store

Usarlo para valores de configuración no sensibles:

- `SPRING_BASE_DATOS_SERVIDOR`
- `SPRING_BASE_DATOS_PUERTO`
- `SPRING_BASE_DATOS_BD`
- `SPRING_BASE_DATOS_ESQUEMA`
- `SPRING_BASE_DATOS_USUARIO`
- `SPRING_BASE_DATOS_SSL`

### Secrets Manager

Usarlo para secretos:

- `SPRING_BASE_DATOS_CLAVE`

Si luego aparecen más secretos, también deben ir aquí.

## Cómo debería verse el consumo en ECS

En una task definition de ECS se puede declarar algo como:

- variables de entorno simples para parámetros no sensibles
- `secrets` para la contraseña de la base de datos

El contenedor recibe esas variables al arrancar y la app Spring las resuelve con `@ConfigurationProperties` o placeholders de entorno.

## Qué pasa con la arquitectura actual basada en EC2

Si no se migra a ECS todavía, hay dos alternativas:

### Opción A: seguir en EC2 y leer secretos desde el host

Terraform puede provisionar SSM y Secrets Manager, pero la instancia EC2 tendría que descargarlos en `user_data.sh` o mediante un proceso de arranque propio.

Esto funciona, pero es menos limpio que ECS porque el host termina teniendo más responsabilidad operativa.

### Opción B: migrar a ECS/Fargate

Es la opción más alineada con tu requerimiento.

Terraform crea el cluster, la service definition y el inyectado de variables. La app queda más desacoplada del host.

## Sobre la validación de persistencia con RDS

La validación correcta no es solo que la aplicación “levante”, sino que:

1. la app arranque con las variables correctas
2. la conexión R2DBC se construya con esos valores
3. las operaciones `POST` y `GET` funcionen contra RDS
4. los logs no muestren errores de credenciales, SSL o conectividad

## Qué se puede afirmar con seguridad hoy

Con la base actual del repositorio:

- sí se puede externalizar la configuración
- sí se puede preparar Terraform para SSM y Secrets Manager
- sí se puede adaptar la app para leer variables de entorno
- no se puede decir que “ya integra ECS” porque ECS no existe todavía en la infraestructura

## Ruta recomendada para cumplir el objetivo completo

1. Crear parámetros en Parameter Store con Terraform.
2. Crear el secreto de la base de datos en Secrets Manager.
3. Crear o migrar la infraestructura a ECS/Fargate.
4. Inyectar parámetros y secretos en la task definition.
5. Ajustar la app para leer únicamente variables externas en producción.
6. Validar la persistencia contra RDS con la app ya levantada.

## Conclusión

Terraform puede cubrir la infraestructura, la seguridad y el suministro de configuración. La aplicación debe acompañar ese cambio para dejar de depender de valores quemados. Y si el objetivo es usar ECS como consumidor de Parameter Store y Secrets Manager, entonces sí hace falta introducir la capa ECS en el despliegue.