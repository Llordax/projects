# Grafana local

El dashboard, las reglas de alerta, el contacto Discord y la política de notificación se aprovisionan desde los archivos de esta carpeta y `provisioning/alerting`.

## Webhook de Discord

1. Copia el archivo `.env.example` de la raíz del proyecto como `.env`.
2. En `.env`, define `DISCORD_WEBHOOK_URL` con la URL del webhook del servidor de Discord.
3. No compartas ni subas `.env` al repositorio: `.gitignore` ya lo excluye.

La URL solo aparece como `$DISCORD_WEBHOOK_URL` en los archivos versionados. Las reglas aprovisionadas se deben modificar en sus archivos YAML; Grafana las muestra como recursos provisionados.
