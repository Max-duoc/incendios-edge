#!/usr/bin/env bash
# Despliega Eureka y Spring Cloud Gateway en su propio EC2.
source "$(dirname "$0")/common.sh"
: "${REGISTRY:?}" "${GITHUB_SHA:?}"

EDGE=$(stack_output EdgeInstanceId)
wait_ssm "$EDGE"

ssm_run "$EDGE" "
set -eu
aws ecr get-login-password --region $AWS_REGION | docker login --username AWS --password-stdin $REGISTRY >/dev/null 2>&1
docker pull -q $REGISTRY/incendios/eureka-server:$GITHUB_SHA
docker pull -q $REGISTRY/incendios/api-gateway:$GITHUB_SHA

param() { aws ssm get-parameter --region $AWS_REGION --name /incendios/\$1 --with-decryption --query Parameter.Value --output text; }
umask 077
JWT=\$(param jwt-secret)
ORIGIN=\$(param origin-secret)
printf 'JWT_SECRET=%s\nORIGIN_SECRET=%s\nEUREKA_URL=http://eureka-server:8761/eureka/\n' \"\$JWT\" \"\$ORIGIN\" > /opt/incendios/gateway.env

docker network inspect edge >/dev/null 2>&1 || docker network create edge >/dev/null
docker rm -f api-gateway eureka-server >/dev/null 2>&1 || true
docker run -d --name eureka-server --network edge --restart unless-stopped --memory 600m \
  -p 8761:8761 $REGISTRY/incendios/eureka-server:$GITHUB_SHA >/dev/null
docker run -d --name api-gateway --network edge --restart unless-stopped --memory 600m \
  --env-file /opt/incendios/gateway.env -p 8080:8080 $REGISTRY/incendios/api-gateway:$GITHUB_SHA >/dev/null

for i in \$(seq 36); do
  if curl -fs http://localhost:8080/actuator/health >/dev/null && curl -fs http://localhost:8761/actuator/health >/dev/null; then
    docker ps --format 'table {{.Names}}\t{{.Image}}\t{{.Status}}'
    exit 0
  fi
  sleep 5
done
echo 'ERROR: Eureka o Gateway no quedaron disponibles'
docker logs --tail 30 api-gateway
exit 1
"
