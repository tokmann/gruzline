-- Инициализация экземпляра PostgreSQL: отдельная база и роль для каждого сервиса (Database per Service).
-- Роль сервиса владеет только своей базой; подключение к чужим базам запрещено.
CREATE ROLE identity_svc     LOGIN PASSWORD 'identity_pwd';
CREATE ROLE order_svc        LOGIN PASSWORD 'order_pwd';
CREATE ROLE trip_svc         LOGIN PASSWORD 'trip_pwd';
CREATE ROLE document_svc     LOGIN PASSWORD 'document_pwd';
CREATE ROLE notification_svc LOGIN PASSWORD 'notification_pwd';

CREATE DATABASE identity_db     OWNER identity_svc;
CREATE DATABASE order_db        OWNER order_svc;
CREATE DATABASE trip_db         OWNER trip_svc;
CREATE DATABASE document_db     OWNER document_svc;
CREATE DATABASE notification_db OWNER notification_svc;

REVOKE CONNECT ON DATABASE identity_db, order_db, trip_db, document_db, notification_db FROM PUBLIC;
GRANT CONNECT ON DATABASE identity_db     TO identity_svc;
GRANT CONNECT ON DATABASE order_db        TO order_svc;
GRANT CONNECT ON DATABASE trip_db         TO trip_svc;
GRANT CONNECT ON DATABASE document_db     TO document_svc;
GRANT CONNECT ON DATABASE notification_db TO notification_svc;

-- Расширения, которые может установить только суперпользователь:
-- earthdistance (поиск заявок в радиусе) — в базе Order Service.
\connect order_db
CREATE EXTENSION IF NOT EXISTS cube;
CREATE EXTENSION IF NOT EXISTS earthdistance;
