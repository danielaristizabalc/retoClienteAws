terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "6.36.0"
    }
  }
}

provider "aws" {
  region = "us-east-1"
}

data "aws_caller_identity" "current" {}

data "aws_vpc" "default" {
  default = true
}

data "aws_subnets" "default" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.default.id]
  }
}

resource "aws_cloudwatch_log_group" "clientes_ecs_api_gateway" {
  name              = "/aws/apigateway/clientes-ecs-api"
  retention_in_days = 7
}

resource "aws_security_group" "alb_security_group" {
  name        = "clientes-ecs-alb-sg"
  description = "Permite acceso HTTP al balanceador de carga ECS"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 65535
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_security_group" "clientes_ecs" {
  name        = "clientes-ecs-sg"
  description = "Permite que el ALB llegue al servicio ECS"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    from_port       = 8080
    to_port         = 8080
    protocol        = "tcp"
    security_groups = [aws_security_group.alb_security_group.id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_s3_bucket" "alb_logs" {
  bucket = "clientes-ecs-alb-logs-${data.aws_caller_identity.current.account_id}"
  force_destroy = true
}

resource "aws_s3_bucket_ownership_controls" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id

  rule {
    object_ownership = "BucketOwnerPreferred"
  }
}

resource "aws_s3_bucket_acl" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id
  acl    = "private"

  depends_on = [aws_s3_bucket_ownership_controls.alb_logs]
}

resource "aws_s3_bucket_public_access_block" "alb_logs" {
  bucket                  = aws_s3_bucket.alb_logs.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id

  versioning_configuration {
    status = "Enabled"
  }
}

data "aws_iam_policy_document" "alb_logs" {
  statement {
    sid = "AWSLogDeliveryAclCheck"

    principals {
      type        = "Service"
      identifiers = ["logdelivery.elasticloadbalancing.amazonaws.com"]
    }

    actions   = ["s3:GetBucketAcl"]
    resources = [aws_s3_bucket.alb_logs.arn]
  }

  statement {
    sid = "AWSLogDeliveryWrite"

    principals {
      type        = "Service"
      identifiers = ["logdelivery.elasticloadbalancing.amazonaws.com"]
    }

    actions   = ["s3:PutObject", "s3:PutObjectAcl"]
    resources = ["${aws_s3_bucket.alb_logs.arn}/clientes-ecs-alb/AWSLogs/${data.aws_caller_identity.current.account_id}/*"]

    condition {
      test     = "StringEquals"
      variable = "s3:x-amz-acl"
      values   = ["bucket-owner-full-control"]
    }
  }
}

resource "aws_s3_bucket_policy" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id
  policy = data.aws_iam_policy_document.alb_logs.json
}

resource "aws_lb" "clientes_alb" {
  name               = "clientes-ecs-alb"
  load_balancer_type = "application"
  internal           = false
  security_groups    = [aws_security_group.alb_security_group.id]
  subnets            = data.aws_subnets.default.ids

  access_logs {
    bucket  = aws_s3_bucket.alb_logs.bucket
    prefix  = "clientes-ecs-alb"
    enabled = true
  }

  depends_on = [aws_s3_bucket_policy.alb_logs]
}

resource "aws_lb_target_group" "clientes_target_group" {
  name        = "clientes-ecs-tg"
  port        = 8080
  protocol    = "HTTP"
  vpc_id      = data.aws_vpc.default.id
  target_type = "ip"

  health_check {
    path                = "/gestor/health"
    matcher             = "200-399"
    healthy_threshold   = 2
    unhealthy_threshold = 2
    timeout             = 5
    interval            = 30
  }
}

resource "aws_lb_listener" "clientes_listener" {
  load_balancer_arn = aws_lb.clientes_alb.arn
  port              = 80
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.clientes_target_group.arn
  }
}

resource "aws_cognito_user_pool" "clientes_pool" {
  name = "clientes-ecs-user-pool"

  username_attributes      = ["email"]
  auto_verified_attributes = ["email"]

  password_policy {
    minimum_length    = 8
    require_lowercase = true
    require_numbers   = true
    require_symbols   = false
    require_uppercase = true
  }
}

resource "aws_cognito_user_pool_client" "clientes_client" {
  name         = "clientes-ecs-app-client"
  user_pool_id = aws_cognito_user_pool.clientes_pool.id

  generate_secret = false

  explicit_auth_flows = [
    "ALLOW_USER_PASSWORD_AUTH",
    "ALLOW_REFRESH_TOKEN_AUTH",
    "ALLOW_USER_SRP_AUTH"
  ]

  prevent_user_existence_errors = "ENABLED"

  allowed_oauth_flows                  = ["code"]
  allowed_oauth_flows_user_pool_client = true
  allowed_oauth_scopes                 = ["openid", "email", "profile"]
  callback_urls                        = ["http://localhost:3000/callback"]
  logout_urls                          = ["http://localhost:3000/logout"]
  supported_identity_providers         = ["COGNITO"]
}

resource "aws_cognito_user_pool_domain" "clientes_domain" {
  domain       = "clientes-ecs-auth-${data.aws_caller_identity.current.account_id}"
  user_pool_id = aws_cognito_user_pool.clientes_pool.id
}

resource "aws_cognito_user" "clientes_test_user" {
  user_pool_id = aws_cognito_user_pool.clientes_pool.id
  username     = var.cognito_test_user_email
  password     = var.cognito_test_user_password

  attributes = {
    email          = var.cognito_test_user_email
    email_verified = "true"
  }

  desired_delivery_mediums = ["EMAIL"]
  force_alias_creation     = true
  message_action           = "SUPPRESS"
}

resource "aws_apigatewayv2_api" "clientes_api" {
  name          = "clientes-ecs-api"
  protocol_type = "HTTP"
  description   = "API Gateway para exponer la app de clientes ECS"

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_apigatewayv2_integration" "clientes_integration" {
  api_id             = aws_apigatewayv2_api.clientes_api.id
  integration_type   = "HTTP_PROXY"
  integration_method = "ANY"
  integration_uri    = "http://${aws_lb.clientes_alb.dns_name}"

  request_parameters = {
    "overwrite:path" = "$request.path"
  }

  depends_on = [aws_lb_listener.clientes_listener]
}

resource "aws_apigatewayv2_authorizer" "clientes_jwt" {
  api_id           = aws_apigatewayv2_api.clientes_api.id
  authorizer_type  = "JWT"
  name             = "clientes-ecs-cognito-authorizer"
  identity_sources = ["$request.header.Authorization"]

  jwt_configuration {
    audience = [aws_cognito_user_pool_client.clientes_client.id]
    issuer   = "https://cognito-idp.us-east-1.amazonaws.com/${aws_cognito_user_pool.clientes_pool.id}"
  }
}

resource "aws_apigatewayv2_route" "get_clientes" {
  api_id             = aws_apigatewayv2_api.clientes_api.id
  route_key          = "GET /gestor/clientes"
  target             = "integrations/${aws_apigatewayv2_integration.clientes_integration.id}"
  authorization_type = "JWT"
  authorizer_id      = aws_apigatewayv2_authorizer.clientes_jwt.id
}

resource "aws_apigatewayv2_route" "post_clientes" {
  api_id             = aws_apigatewayv2_api.clientes_api.id
  route_key          = "POST /gestor/clientes"
  target             = "integrations/${aws_apigatewayv2_integration.clientes_integration.id}"
  authorization_type = "JWT"
  authorizer_id      = aws_apigatewayv2_authorizer.clientes_jwt.id
}

resource "aws_apigatewayv2_route" "health_clientes" {
  api_id             = aws_apigatewayv2_api.clientes_api.id
  route_key          = "GET /gestor/health"
  target             = "integrations/${aws_apigatewayv2_integration.clientes_integration.id}"
  authorization_type = "JWT"
  authorizer_id      = aws_apigatewayv2_authorizer.clientes_jwt.id
}

resource "aws_apigatewayv2_stage" "clientes_stage" {
  api_id      = aws_apigatewayv2_api.clientes_api.id
  name        = "$default"
  auto_deploy = true

  access_log_settings {
    destination_arn = aws_cloudwatch_log_group.clientes_ecs_api_gateway.arn
    format = jsonencode({
      requestId        = "$context.requestId"
      sourceIp         = "$context.identity.sourceIp"
      requestTime      = "$context.requestTime"
      httpMethod       = "$context.httpMethod"
      routeKey         = "$context.routeKey"
      status           = "$context.status"
      protocol         = "$context.protocol"
      responseLength   = "$context.responseLength"
      integrationError = "$context.integrationErrorMessage"
    })
  }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_ssm_parameter" "base_datos_servidor" {
  name  = "/clientes-ecs/app/base-datos/servidor"
  type  = "String"
  value = "servidor"
}

resource "aws_ssm_parameter" "base_datos_puerto" {
  name  = "/clientes-ecs/app/base-datos/puerto"
  type  = "String"
  value = "puerto"
}

resource "aws_ssm_parameter" "base_datos_bd" {
  name  = "/clientes-ecs/app/base-datos/base-datos"
  type  = "String"
  value = "bd"
}

resource "aws_ssm_parameter" "base_datos_esquema" {
  name  = "/clientes-ecs/app/base-datos/esquema"
  type  = "String"
  value = "esquema"
}

resource "aws_ssm_parameter" "base_datos_usuario" {
  name  = "/clientes-ecs/app/base-datos/usuario"
  type  = "String"
  value = "usuario"
}

resource "aws_ssm_parameter" "base_datos_ssl" {
  name  = "/clientes-ecs/app/base-datos/ssl"
  type  = "String"
  value = "true"
}

resource "aws_secretsmanager_secret" "base_datos_clave" {
  name_prefix = "${var.project_name}-base-datos-clave-"
}

resource "aws_secretsmanager_secret_version" "base_datos_clave" {
  secret_id     = aws_secretsmanager_secret.base_datos_clave.id
  secret_string = "clave*"
}

resource "aws_cloudwatch_log_group" "clientes_ecs" {
  name              = var.log_group_name
  retention_in_days = 7
}

resource "aws_ecr_repository" "clientes_api" {
  name                 = var.ecr_repository_name
  image_tag_mutability = "MUTABLE"
  force_delete         = true

  image_scanning_configuration {
    scan_on_push = true
  }
}

data "aws_iam_policy_document" "ecs_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "ecs_task_execution_role" {
  name               = "${var.project_name}-ecs-execution-role"
  assume_role_policy = data.aws_iam_policy_document.ecs_assume_role.json
}

resource "aws_iam_role_policy_attachment" "ecs_task_execution_managed" {
  role       = aws_iam_role.ecs_task_execution_role.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
}

data "aws_iam_policy_document" "ecs_task_execution_secrets" {
  statement {
    actions = [
      "ssm:GetParameter",
      "ssm:GetParameters",
      "secretsmanager:GetSecretValue",
      "secretsmanager:DescribeSecret"
    ]

    resources = [
      aws_ssm_parameter.base_datos_servidor.arn,
      aws_ssm_parameter.base_datos_puerto.arn,
      aws_ssm_parameter.base_datos_bd.arn,
      aws_ssm_parameter.base_datos_esquema.arn,
      aws_ssm_parameter.base_datos_usuario.arn,
      aws_ssm_parameter.base_datos_ssl.arn,
      aws_secretsmanager_secret.base_datos_clave.arn
    ]
  }
}

resource "aws_iam_policy" "ecs_task_execution_secrets" {
  name   = "${var.project_name}-ecs-execution-secrets"
  policy = data.aws_iam_policy_document.ecs_task_execution_secrets.json
}

resource "aws_iam_role_policy_attachment" "ecs_task_execution_secrets" {
  role       = aws_iam_role.ecs_task_execution_role.name
  policy_arn = aws_iam_policy.ecs_task_execution_secrets.arn
}

resource "aws_ecs_cluster" "clientes" {
  name = var.ecs_cluster_name
}

resource "aws_lb_target_group" "clientes_ecs" {
  name        = substr("${var.project_name}-ecs-tg", 0, 32)
  port        = var.container_port
  protocol    = "HTTP"
  vpc_id      = data.aws_vpc.default.id
  target_type = "ip"

  health_check {
    path                = var.health_check_path
    matcher             = "200-399"
    healthy_threshold   = 2
    unhealthy_threshold = 2
    timeout             = 5
    interval            = 30
  }
}

resource "aws_ecs_task_definition" "clientes" {
  family                   = var.task_family
  cpu                      = var.task_cpu
  memory                   = var.task_memory
  network_mode             = "awsvpc"
  requires_compatibilities = ["FARGATE"]
  execution_role_arn       = aws_iam_role.ecs_task_execution_role.arn

  container_definitions = jsonencode([
    {
      name      = var.container_name
      image     = "${aws_ecr_repository.clientes_api.repository_url}:${var.image_tag}"
      essential = true
      portMappings = [
        {
          containerPort = var.container_port
          hostPort      = var.container_port
          protocol      = "tcp"
        }
      ]
      secrets = [
        {
          name      = "SPRING_BASE_DATOS_SERVIDOR"
          valueFrom = aws_ssm_parameter.base_datos_servidor.arn
        },
        {
          name      = "SPRING_BASE_DATOS_PUERTO"
          valueFrom = aws_ssm_parameter.base_datos_puerto.arn
        },
        {
          name      = "SPRING_BASE_DATOS_BD"
          valueFrom = aws_ssm_parameter.base_datos_bd.arn
        },
        {
          name      = "SPRING_BASE_DATOS_ESQUEMA"
          valueFrom = aws_ssm_parameter.base_datos_esquema.arn
        },
        {
          name      = "SPRING_BASE_DATOS_USUARIO"
          valueFrom = aws_ssm_parameter.base_datos_usuario.arn
        },
        {
          name      = "SPRING_BASE_DATOS_SSL"
          valueFrom = aws_ssm_parameter.base_datos_ssl.arn
        },
        {
          name      = "SPRING_BASE_DATOS_CLAVE"
          valueFrom = aws_secretsmanager_secret.base_datos_clave.arn
        }
      ]
      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.clientes_ecs.name
          awslogs-region        = "us-east-1"
          awslogs-stream-prefix = var.container_name
        }
      }
    }
  ])
}

resource "aws_ecs_service" "clientes" {
  name            = var.service_name
  cluster         = aws_ecs_cluster.clientes.id
  task_definition = aws_ecs_task_definition.clientes.arn
  desired_count   = var.desired_count
  launch_type     = "FARGATE"

  platform_version                  = "LATEST"
  health_check_grace_period_seconds = 60

  network_configuration {
    subnets          = data.aws_subnets.default.ids
    security_groups  = [aws_security_group.clientes_ecs.id]
    assign_public_ip = true
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.clientes_ecs.arn
    container_name   = var.container_name
    container_port   = var.container_port
  }

  depends_on = [aws_lb_listener.clientes_listener]
}

output "ecr_repository_url" {
  value       = aws_ecr_repository.clientes_api.repository_url
  description = "URL del repositorio ECR para publicar la imagen"
}

output "ecs_cluster_name" {
  value       = aws_ecs_cluster.clientes.name
  description = "Nombre del cluster ECS"
}

output "ecs_service_name" {
  value       = aws_ecs_service.clientes.name
  description = "Nombre del servicio ECS"
}

output "ecs_log_group_name" {
  value       = aws_cloudwatch_log_group.clientes_ecs.name
  description = "Log group usado por ECS"
}

output "api_gateway_url" {
  value       = aws_apigatewayv2_api.clientes_api.api_endpoint
  description = "URL base de API Gateway"
}

output "load_balancer_dns" {
  value       = aws_lb.clientes_alb.dns_name
  description = "DNS del ALB"
}

output "alb_listener_arn" {
  value       = aws_lb_listener.clientes_listener.arn
  description = "ARN del listener del ALB"
}

output "cognito_user_pool_id" {
  value       = aws_cognito_user_pool.clientes_pool.id
  description = "ID del user pool de Cognito"
}

output "cognito_user_pool_client_id" {
  value       = aws_cognito_user_pool_client.clientes_client.id
  description = "ID del cliente de Cognito"
}

output "cognito_domain" {
  value       = aws_cognito_user_pool_domain.clientes_domain.domain
  description = "Dominio Hosted UI de Cognito"
}

output "cognito_issuer" {
  value       = "https://cognito-idp.us-east-1.amazonaws.com/${aws_cognito_user_pool.clientes_pool.id}"
  description = "Issuer para el authorizer JWT"
}

output "cognito_test_user" {
  value       = aws_cognito_user.clientes_test_user.username
  description = "Usuario de prueba de Cognito"
}