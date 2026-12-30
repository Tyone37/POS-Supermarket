# Ephemeral Railway demo only. Never use an existing database or real customer data.
set -eu
# Hex encoding avoids interpolation of BCrypt dollar signs in deployment variables.
case "${POS_DEMO_HASH_HEX:-}" in
    ''|*[!0-9a-fA-F]*) echo "Missing or invalid POS_DEMO_HASH_HEX" >&2; exit 1 ;;
esac
[ "${#POS_DEMO_HASH_HEX}" -eq 120 ] || exit 1
dir=$(mktemp -d)
socket=$dir/mysql.sock
password=$(cat /proc/sys/kernel/random/uuid)
server() {
    mysqld --no-defaults --datadir="$dir" --socket="$socket" --pid-file="$dir/server.pid" \
        --bind-address=127.0.0.1 --mysqlx=OFF --performance-schema=OFF \
        --innodb-buffer-pool-size=32M --key-buffer-size=4M --max-connections=12 \
        --table-open-cache=128 --secure-file-priv=NULL --skip-log-bin "$@"
}
server --initialize-insecure
server &
db=$!
sql() { mysql --no-defaults --socket="$socket" -uroot "$@"; }
n=0
until sql -e 'SELECT 1' >/dev/null 2>&1; do
    kill -0 "$db"
    n=$((n+1))
    [ "$n" -lt 90 ] || exit 1
    sleep 1
done
sql <<SQL
ALTER USER 'root'@'localhost' IDENTIFIED BY '$password';
CREATE DATABASE pos CHARACTER SET utf8mb4;
CREATE USER 'app'@'127.0.0.1' IDENTIFIED BY '$password';
GRANT SELECT, INSERT, UPDATE, DELETE ON pos.* TO 'app'@'127.0.0.1';
SQL
for file in schema.sql seed.sql dev-sample-data.sql; do
    MYSQL_PWD="$password" sql pos < "$file"
done
MYSQL_PWD="$password" sql pos -e "UPDATE accounts SET password_hash=UNHEX('$POS_DEMO_HASH_HEX')"
unset POS_DEMO_HASH_HEX
export POS_DB_USERNAME=app POS_DB_PASSWORD="$password"
export POS_DB_URL='jdbc:mysql://127.0.0.1:3306/pos?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true'
exec java -Xmx180m -Xss512k -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -jar app.jar \
    --server.port="${PORT:-8080}" --spring.datasource.hikari.maximum-pool-size=4 \
    --server.tomcat.threads.max=12 --server.tomcat.threads.min-spare=2 \
    --server.servlet.session.cookie.secure=true
