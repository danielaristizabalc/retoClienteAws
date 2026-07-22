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

resource "aws_cloudwatch_log_group" "clientes_app" {
  name              = "/ec2/clientes-app"
  retention_in_days = 7
}

resource "aws_cloudwatch_log_group" "clientes_api_gateway" {
  name              = "/aws/apigateway/clientes-api"
  retention_in_days = 7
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

resource "aws_security_group" "securityGroup" {
  name        = "securityGroup"
  description = "Permitir acceso HTTP y acceso a internet"

  ingress {
    from_port       = 80
    to_port         = 80
    protocol        = "tcp"
    security_groups = [aws_security_group.alb_security_group.id]
  }

  ingress {
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    from_port   = 22
    to_port     = 22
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

resource "aws_security_group" "alb_security_group" {
  name        = "clientes-alb-sg"
  description = "Permite acceso HTTP al balanceador de carga"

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

resource "aws_s3_bucket" "alb_logs" {
  bucket = "clientes-alb-logs-${data.aws_caller_identity.current.account_id}"
  force_delete         = true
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
    resources = ["${aws_s3_bucket.alb_logs.arn}/clientes-alb/AWSLogs/${data.aws_caller_identity.current.account_id}/*"]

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

data "aws_iam_policy_document" "ec2_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "ec2_role" {
  name               = "clientes-ec2-role"
  assume_role_policy = data.aws_iam_policy_document.ec2_assume_role.json
}

data "aws_iam_policy_document" "ec2_cloudwatch_logs" {
  statement {
    actions = [
      "logs:CreateLogStream",
      "logs:PutLogEvents",
      "logs:DescribeLogStreams"
    ]

    resources = ["${aws_cloudwatch_log_group.clientes_app.arn}:*"]
  }
}

resource "aws_iam_policy" "ec2_cloudwatch_logs" {
  name   = "clientes-ec2-cloudwatch-logs"
  policy = data.aws_iam_policy_document.ec2_cloudwatch_logs.json
}

data "aws_iam_policy_document" "ec2_parameter_store" {
  statement {
    actions = [
      "ssm:GetParameter",
      "ssm:GetParameters"
    ]

    resources = [
      aws_ssm_parameter.base_datos_servidor.arn,
      aws_ssm_parameter.base_datos_puerto.arn,
      aws_ssm_parameter.base_datos_bd.arn,
      aws_ssm_parameter.base_datos_esquema.arn,
      aws_ssm_parameter.base_datos_usuario.arn,
      aws_ssm_parameter.base_datos_ssl.arn
    ]
  }
}

resource "aws_iam_policy" "ec2_parameter_store" {
  name   = "clientes-ec2-parameter-store"
  policy = data.aws_iam_policy_document.ec2_parameter_store.json
}

resource "aws_iam_role_policy_attachment" "ec2_parameter_store" {
  role       = aws_iam_role.ec2_role.name
  policy_arn = aws_iam_policy.ec2_parameter_store.arn
}

data "aws_iam_policy_document" "ec2_secrets_manager" {
  statement {
    actions = [
      "secretsmanager:GetSecretValue",
      "secretsmanager:DescribeSecret"
    ]

    resources = [aws_secretsmanager_secret.base_datos_clave.arn]
  }
}

resource "aws_iam_policy" "ec2_secrets_manager" {
  name   = "clientes-ec2-secrets-manager"
  policy = data.aws_iam_policy_document.ec2_secrets_manager.json
}

resource "aws_iam_role_policy_attachment" "ec2_secrets_manager" {
  role       = aws_iam_role.ec2_role.name
  policy_arn = aws_iam_policy.ec2_secrets_manager.arn
}

resource "aws_iam_role_policy_attachment" "ec2_cloudwatch_logs" {
  role       = aws_iam_role.ec2_role.name
  policy_arn = aws_iam_policy.ec2_cloudwatch_logs.arn
}

resource "aws_iam_instance_profile" "ec2_profile" {
  name = "clientes-ec2-profile"
  role = aws_iam_role.ec2_role.name
}

resource "aws_key_pair" "keypair" {
  key_name   = "terraform-keypair"
  public_key = file("ruta")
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

resource "aws_ssm_parameter" "base_datos_servidor" {
  name  = "/clientes/app/base-datos/servidor"
  type  = "String"
  value = "servidor"
}

resource "aws_ssm_parameter" "base_datos_puerto" {
  name  = "/clientes/app/base-datos/puerto"
  type  = "String"
  value = "puerto"
}

resource "aws_ssm_parameter" "base_datos_bd" {
  name  = "/clientes/app/base-datos/base-datos"
  type  = "String"
  value = "bd"
}

resource "aws_ssm_parameter" "base_datos_esquema" {
  name  = "/clientes/app/base-datos/esquema"
  type  = "String"
  value = "esquema"
}

resource "aws_ssm_parameter" "base_datos_usuario" {
  name  = "/clientes/app/base-datos/usuario"
  type  = "String"
  value = "usuario"
}

resource "aws_ssm_parameter" "base_datos_ssl" {
  name  = "/clientes/app/base-datos/ssl"
  type  = "String"
  value = "true"
}

resource "aws_secretsmanager_secret" "base_datos_clave" {
  name = "clientes-app/base-datos/clave"
}

resource "aws_secretsmanager_secret_version" "base_datos_clave" {
  secret_id     = aws_secretsmanager_secret.base_datos_clave.id
  secret_string = "clave"
}

resource "aws_cognito_user_pool" "clientes_pool" {
  name = "clientes-user-pool"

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
  name         = "clientes-app-client"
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
  domain       = "clientes-auth-${data.aws_caller_identity.current.account_id}"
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
  name          = "clientes-api"
  protocol_type = "HTTP"
  description   = "API Gateway para exponer la app de clientes"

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
  name             = "clientes-cognito-authorizer"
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
    destination_arn = aws_cloudwatch_log_group.clientes_api_gateway.arn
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

resource "aws_lb" "clientes_alb" {
  name               = "clientes-alb"
  load_balancer_type = "application"
  internal           = false
  security_groups    = [aws_security_group.alb_security_group.id]
  subnets            = data.aws_subnets.default.ids

  access_logs {
    bucket  = aws_s3_bucket.alb_logs.bucket
    prefix  = "clientes-alb"
    enabled = true
  }

  depends_on = [aws_s3_bucket_policy.alb_logs]
}

resource "aws_lb_target_group" "clientes_target_group" {
  name        = "clientes-tg"
  port        = 80
  protocol    = "HTTP"
  vpc_id      = data.aws_vpc.default.id
  target_type = "instance"

  health_check {
    path                = "/gestor/health"
    matcher             = "200-399"
    healthy_threshold   = 2
    unhealthy_threshold = 2
    timeout             = 5
    interval            = 30
  }
}

resource "aws_lb_target_group_attachment" "clientes_attachment" {
  target_group_arn = aws_lb_target_group.clientes_target_group.arn
  target_id        = aws_instance.ec2.id
  port             = 80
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

resource "aws_instance" "ec2" {
  ami                         = "ami-01edba92f9036f76e"
  instance_type               = "t3.micro"
  user_data                   = file("user_data.sh")
  key_name                    = aws_key_pair.keypair.key_name
  iam_instance_profile        = aws_iam_instance_profile.ec2_profile.name
  vpc_security_group_ids      = [aws_security_group.securityGroup.id]
  associate_public_ip_address = true

  depends_on = [aws_cloudwatch_log_group.clientes_app]

}

resource "aws_cloudwatch_metric_alarm" "ec2_cpu_high" {
  alarm_name          = "clientes-ec2-cpu-high"
  alarm_description   = "Alerta cuando la instancia EC2 supera 80% de CPU de forma sostenida"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  datapoints_to_alarm = 2
  metric_name         = "CPUUtilization"
  namespace           = "AWS/EC2"
  period              = 300
  statistic           = "Average"
  threshold           = 80
  treat_missing_data  = "missing"

  dimensions = {
    InstanceId = aws_instance.ec2.id
  }
}

resource "aws_cloudwatch_metric_alarm" "alb_unhealthy_hosts" {
  alarm_name          = "clientes-alb-unhealthy-hosts"
  alarm_description   = "Alerta cuando el target group del ALB reporta al menos un host no saludable"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  evaluation_periods  = 2
  datapoints_to_alarm = 2
  metric_name         = "UnHealthyHostCount"
  namespace           = "AWS/ApplicationELB"
  period              = 60
  statistic           = "Average"
  threshold           = 1
  treat_missing_data  = "notBreaching"

  dimensions = {
    LoadBalancer = aws_lb.clientes_alb.arn_suffix
    TargetGroup  = aws_lb_target_group.clientes_target_group.arn_suffix
  }
}

output "public_ip" {
  value = aws_instance.ec2.public_ip
}

output "load_balancer_dns" {
  value = aws_lb.clientes_alb.dns_name
}

output "alb_listener_arn" {
  value = aws_lb_listener.clientes_listener.arn
}

output "alb_security_group_id" {
  value = aws_security_group.alb_security_group.id
}

output "cognito_user_pool_id" {
  value = aws_cognito_user_pool.clientes_pool.id
}

output "cognito_user_pool_client_id" {
  value = aws_cognito_user_pool_client.clientes_client.id
}

output "cognito_domain" {
  value = aws_cognito_user_pool_domain.clientes_domain.domain
}

output "cognito_issuer" {
  value = "https://cognito-idp.us-east-1.amazonaws.com/${aws_cognito_user_pool.clientes_pool.id}"
}

output "cognito_test_user" {
  value = aws_cognito_user.clientes_test_user.username
}