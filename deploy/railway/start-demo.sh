set -eu
: "${SPRING_DATASOURCE_URL:?Missing MySQL JDBC URL}"
: "${SPRING_DATASOURCE_USERNAME:?Missing MySQL user}"
: "${SPRING_DATASOURCE_PASSWORD:?Missing MySQL password}"
export POS_WAIT_FOR_MYSQL=true
exec java -Xmx210m -Xss512k -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -jar app.jar \
    --server.port="${PORT:-8080}" --spring.datasource.hikari.maximum-pool-size=4 \
    --spring.datasource.hikari.minimum-idle=0 --spring.datasource.hikari.idle-timeout=60000 \
    --spring.datasource.hikari.connection-timeout=60000 \
    --server.tomcat.threads.max=12 --server.tomcat.threads.min-spare=2 \
    --server.servlet.session.cookie.secure=true
