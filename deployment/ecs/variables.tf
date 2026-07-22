variable "project_name" {
  type        = string
  default     = "clientes"
  description = "Nombre base usado para prefijos y recursos de ECS/ECR"
}

variable "ecs_cluster_name" {
  type        = string
  default     = "clientes-ecs-cluster"
  description = "Nombre del cluster ECS"
}

variable "service_name" {
  type        = string
  default     = "clientes-api-service"
  description = "Nombre del servicio ECS"
}

variable "task_family" {
  type        = string
  default     = "clientes-api-task"
  description = "Familia de la task definition"
}

variable "container_name" {
  type        = string
  default     = "cliente-api"
  description = "Nombre lógico del contenedor dentro de la task"
}

variable "ecr_repository_name" {
  type        = string
  default     = "clientes-ecs-api"
  description = "Nombre del repositorio ECR"
}

variable "image_tag" {
  type        = string
  default     = "latest"
  description = "Tag de la imagen publicada en ECR"
}

variable "container_port" {
  type        = number
  default     = 8080
  description = "Puerto expuesto por el contenedor"
}

variable "task_cpu" {
  type        = number
  default     = 256
  description = "CPU de la task Fargate"
}

variable "task_memory" {
  type        = number
  default     = 512
  description = "Memoria de la task Fargate"
}

variable "desired_count" {
  type        = number
  default     = 1
  description = "Cantidad deseada de tareas ECS"
}

variable "cognito_test_user_email" {
  type        = string
  description = "Email del usuario de prueba de Cognito"
}

variable "cognito_test_user_password" {
  type        = string
  description = "Password temporal del usuario de prueba de Cognito"
  sensitive   = true
}

variable "health_check_path" {
  type        = string
  default     = "/gestor/health"
  description = "Ruta usada por el target group para health checks"
}

variable "log_group_name" {
  type        = string
  default     = "/ecs/clientes-ecs-api"
  description = "CloudWatch log group usado por la tarea ECS"
}