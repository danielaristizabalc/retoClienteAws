#!/bin/bash
set -e

yum update -y
yum install -y docker awscli jq
systemctl enable docker
systemctl start docker
usermod -a -G docker ec2-user

REGION="us-east-1"
BASE_DATOS_SERVIDOR=$(aws ssm get-parameter --region "$REGION" --name "/clientes/app/base-datos/servidor" --query 'Parameter.Value' --output text)
BASE_DATOS_PUERTO=$(aws ssm get-parameter --region "$REGION" --name "/clientes/app/base-datos/puerto" --query 'Parameter.Value' --output text)
BASE_DATOS_BD=$(aws ssm get-parameter --region "$REGION" --name "/clientes/app/base-datos/base-datos" --query 'Parameter.Value' --output text)
BASE_DATOS_ESQUEMA=$(aws ssm get-parameter --region "$REGION" --name "/clientes/app/base-datos/esquema" --query 'Parameter.Value' --output text)
BASE_DATOS_USUARIO=$(aws ssm get-parameter --region "$REGION" --name "/clientes/app/base-datos/usuario" --query 'Parameter.Value' --output text)
BASE_DATOS_SSL=$(aws ssm get-parameter --region "$REGION" --name "/clientes/app/base-datos/ssl" --query 'Parameter.Value' --output text)
BASE_DATOS_CLAVE=$(aws secretsmanager get-secret-value --region "$REGION" --secret-id "clientes-app/base-datos/clave" --query 'SecretString' --output text)

docker run -d --name cliente-api \
	--restart unless-stopped \
	--log-driver awslogs \
	--log-opt awslogs-region=us-east-1 \
	--log-opt awslogs-group=/ec2/clientes-app \
	-p 80:8080 \
	-e SPRING_BASE_DATOS_SERVIDOR="$BASE_DATOS_SERVIDOR" \
	-e SPRING_BASE_DATOS_PUERTO="$BASE_DATOS_PUERTO" \
	-e SPRING_BASE_DATOS_BD="$BASE_DATOS_BD" \
	-e SPRING_BASE_DATOS_ESQUEMA="$BASE_DATOS_ESQUEMA" \
	-e SPRING_BASE_DATOS_USUARIO="$BASE_DATOS_USUARIO" \
	-e SPRING_BASE_DATOS_CLAVE="$BASE_DATOS_CLAVE" \
	-e SPRING_BASE_DATOS_SSL="$BASE_DATOS_SSL" \
	danielaristy/cliente-api:latest