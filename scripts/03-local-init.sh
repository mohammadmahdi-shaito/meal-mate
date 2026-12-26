#!/bin/sh
set -eu
# Docker MariaDB initialization executes .sh in entrypoint context. Run root client via local socket.
if [ "${MEALMATE_DEMO:-false}" = "true" ]; then
  mariadb -uroot -p"$MARIADB_ROOT_PASSWORD" < /opt/mealmate-demo.sql
fi
mariadb -uroot -p"$MARIADB_ROOT_PASSWORD" -e "REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'mealmate_app'@'%';"
sed "s/'mealmate_app'@'localhost'/'mealmate_app'@'%'/g" /opt/mealmate-grants.sql | mariadb -uroot -p"$MARIADB_ROOT_PASSWORD"
