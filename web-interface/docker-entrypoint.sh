#!/bin/bash
set -e
# Configure WildFly au premier demarrage (datasource Neon via variables d'environnement,
# aucun secret dans l'image). Le marqueur evite de rejouer le CLI a chaque restart.
if [ ! -f "$JBOSS_HOME/standalone/configuration/.immogest-configured" ]; then
  {
    echo "embed-server --server-config=standalone-full.xml --std-out=echo"
    cat /opt/immogest/setup.cli
    echo "stop-embedded-server"
  } > /tmp/immogest-setup.cli
  "$JBOSS_HOME/bin/jboss-cli.sh" --file=/tmp/immogest-setup.cli
  touch "$JBOSS_HOME/standalone/configuration/.immogest-configured"
fi
# S-13 : profil HTTPS local, uniquement si IMMOGEST_HTTPS_ENABLED=true
# (docker-compose.https.yml). Certificat auto-signe genere localement
# dans le conteneur, jamais commite ni present dans l'image. Equivalent
# manuel : keytool -genkeypair -alias immogest -keyalg RSA -keysize 2048
# -validity 365 -storetype PKCS12 -keystore immogest-https.p12
# -dname "CN=localhost, O=ImmoGest, C=MA" -ext SAN=dns:localhost,ip:127.0.0.1
if [ "$IMMOGEST_HTTPS_ENABLED" = "true" ]; then
  KEYSTORE="$JBOSS_HOME/standalone/configuration/immogest-https.p12"
  if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -alias immogest -keyalg RSA -keysize 2048 -validity 365 \
      -storetype PKCS12 -keystore "$KEYSTORE" \
      -storepass "$IMMOGEST_HTTPS_KEYSTORE_PASSWORD" \
      -keypass "$IMMOGEST_HTTPS_KEYSTORE_PASSWORD" \
      -dname "CN=localhost, O=ImmoGest, C=MA" \
      -ext "SAN=dns:localhost,ip:127.0.0.1"
  fi
  if [ ! -f "$JBOSS_HOME/standalone/configuration/.immogest-https-configured" ]; then
    {
      echo "embed-server --server-config=standalone-full.xml --std-out=echo"
      cat /opt/immogest/setup-https.cli
      echo "stop-embedded-server"
    } > /tmp/immogest-setup-https.cli
    "$JBOSS_HOME/bin/jboss-cli.sh" --file=/tmp/immogest-setup-https.cli
    touch "$JBOSS_HOME/standalone/configuration/.immogest-https-configured"
  fi
fi
exec "$JBOSS_HOME/bin/standalone.sh" -c standalone-full.xml -b 0.0.0.0 -bmanagement 0.0.0.0
