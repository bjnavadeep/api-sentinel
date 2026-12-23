#!/bin/sh
set -eu

# Optional managed-MySQL CA mounted as a host secret file. This truststore
# contains only public trust anchors (never a private key).
# Connector/J uses it only if the operator configures the JDBC URL accordingly.
if [ -r /etc/secrets/mysql-ca.pem ]; then
    umask 077
    if [ -e /tmp/sentinel-mysql-trust.p12 ]; then
        rm -f /tmp/sentinel-mysql-trust.p12
    fi
    keytool -importcert -noprompt -alias mysql-provider-ca \
        -file /etc/secrets/mysql-ca.pem \
        -keystore /tmp/sentinel-mysql-trust.p12 \
        -storetype PKCS12 -storepass changeit >/dev/null
fi

exec java -jar /app/app.jar
