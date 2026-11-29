#!/usr/bin/env bash
# Удаление прототипа из кластера вместе с томом базы данных
kubectl delete namespace gruzline --ignore-not-found
