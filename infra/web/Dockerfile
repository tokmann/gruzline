# Образ веб-клиента: статические файлы HTML/CSS/JS и nginx,
# который перенаправляет запросы /api/** в API Gateway (адрес задает GATEWAY_URL).
FROM nginx:1.29-alpine
ENV GATEWAY_URL=http://gateway:8080
COPY infra/web/default.conf.template /etc/nginx/templates/default.conf.template
COPY web/ /usr/share/nginx/html/
