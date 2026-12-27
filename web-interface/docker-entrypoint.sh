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
exec "$JBOSS_HOME/bin/standalone.sh" -c standalone-full.xml -b 0.0.0.0 -bmanagement 0.0.0.0
