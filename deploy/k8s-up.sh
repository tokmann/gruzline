#!/usr/bin/env bash
# Сборка образов и развертывание прототипа в локальном кластере Kubernetes
# (Kubernetes в Docker Desktop: образы из локального Docker доступны кластеру без реестра).
set -euo pipefail
cd "$(dirname "$0")/.."
if [ "$(kubectl config current-context)" != "docker-desktop" ]; then
  echo "Требуется локальный контекст docker-desktop. Включите Kubernetes в Docker Desktop."
  exit 1
fi
TAG=1.0.0
SERVICES="identity-service order-service trip-service document-service notification-service gateway"

echo "== Сборка образов"
for m in $SERVICES; do
  docker build -q -t "gruzline/$m:$TAG" --build-arg MODULE="$m" .
done
docker build -q -t "gruzline/web:$TAG" -f infra/web/Dockerfile .
docker images "gruzline/*"

echo "== Развертывание"
kubectl apply -f k8s/namespace.yaml
kubectl -n gruzline create configmap postgres-init --from-file=infra/postgres/init.sql \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -k k8s

echo "== Ожидание готовности"
kubectl -n gruzline rollout status statefulset/postgres --timeout=300s
for d in redis $SERVICES web; do
  kubectl -n gruzline rollout status "deployment/$d" --timeout=600s
done
kubectl -n gruzline get pods -o wide
echo "Веб-клиент: http://localhost:30080"
