# Sensi GameSpace Pro — Ultra

## Gerar o APK (só com o celular ou PC, sem Android Studio)
1. Crie um repositório no GitHub e envie o CONTEÚDO desta pasta (inclusive a pasta oculta `.github`).
2. Aba **Actions** → "Gerar APK" → aguarde terminar.
3. Baixe o artefato **SensiGameSpacePro-apk**, extraia e instale o `app-debug.apk`.
Alternativa: abrir a pasta no Android Studio e usar Build > Build APK.

## Permissões opcionais (uma vez, com depuração USB ligada)
    adb shell pm grant com.sensi.gamespace android.permission.WRITE_SECURE_SETTINGS   # resolução/DPI
    adb shell pm grant com.sensi.gamespace android.permission.DUMP                    # FPS (experimental)
Em Xiaomi/Redmi/POCO ative também "Depuração USB (configurações de segurança)".

## Se a tela ficar errada
    adb shell wm size reset
    adb shell wm density reset

## Banco de celulares
A lista embutida cobre os modelos principais das marcas pedidas, mas NÃO todos.
Para ampliar (Android): baixe o CSV "supported devices" do Google Play
(https://storage.googleapis.com/play_public/supported_devices.csv) e use IMPORTAR BANCO.
Isso também melhora a detecção automática. Formato próprio aceito: `Marca|modelo1;modelo2`.
Importar outra vez substitui o arquivo importado anterior.

## Limites do Android
- FPS de outro app: não há API pública; o método com DUMP pode não funcionar no seu aparelho (mostra N/D).
- Uso de CPU: bloqueado; o app mostra a frequência atual em relação à máxima.
- GPU: normalmente bloqueada (N/D).
- Temperatura: da bateria, não do processador.
- Resolução: nunca acima da nativa e sempre na proporção da sua tela.
- Sensi: ponto de partida calculado, não testado aparelho por aparelho.
