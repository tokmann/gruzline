#!/usr/bin/env bash
# Состояние развертывания: узлы, поды, сервисы, тома
kubectl get nodes
kubectl -n gruzline get deployments,statefulsets
kubectl -n gruzline get pods -o wide
kubectl -n gruzline get services,pvc
