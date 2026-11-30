================================================================
BOM DIA, GRAÇAS A DEUS — VERSÃO 2.1.0
(frases do dia: Acordando com Sabedoria) (PROJETO ANDROID / APK)
================================================================

Este pacote contém o projeto Android completo (Kotlin + WebView +
AlarmManager nativo), já configurado com:
- 2.000 frases únicas (incluindo 320 frases de Bom Dia)
- 34 orações únicas na aba "Momentos de Oração" (todas da sua pasta
  Orações + orações católicas clássicas, Rezando em Família e Antes de Dormir)
- Música cristã instrumental offline + Modo Silencioso
- Layout fixo em pé (retrato), mantendo visíveis a barra superior
  (hora/bateria) e os 3 botões inferiores do Android
- Frase da Manhã no HORÁRIO EXATO escolhido (mesmo com o app fechado)
- ALARME da oração antes de dormir: toca com som de alarme e mostra a tela
  "Oração antes de dormir" (até com o celular bloqueado), com os botões
  "Rezado, posso dormir em paz" (marca a meta e desliga) e "Adiar 10 min".
  Se a oração da noite já foi marcada no app, o alarme não toca naquela noite.
- ALARME da oração da manhã com "Rezado, vamos trabalhar!" (seg a sex)
  ou "Rezado, pode começar o dia!" (sábado e domingo) e "Adiar 10 min".
- Meta diária com confirmação, contador de sequência e sugestão proativa
- Aba Sobre com versão 2.0.0 e e-mail para elogios/sugestões (dvabrao@gmail.com)

COMO GERAR O ARQUIVO .APK NO COMPUTADOR (3 PASSOS):
1. Instale o Android Studio (gratuito em developer.android.com/studio).
2. Descompacte este arquivo .zip e abra a pasta "AcordandoComSabedoria_Android"
   no Android Studio (File > Open).
3. Aguarde a sincronização do Gradle terminar e clique no menu superior:
   Build > Build Bundle(s) / APK(s) > Build APK(s).

O arquivo .apk pronto para instalar no seu celular Android aparecerá em:
app/build/outputs/apk/debug/app-debug.apk

NA PRIMEIRA ABERTURA NO CELULAR:
- Permita as notificações quando o app pedir.
- Se aparecer o aviso amarelo na aba Metas, toque em "Liberar agora"
  (Alarmes e lembretes) e em "Liberar" (notificações em tela cheia).
- Use o botão "Testar Alarme" na aba Metas para ouvir o alarme da noite.

COMO ATUALIZAR AS FRASES NO FUTURO:
- Basta substituir app/src/main/assets/index.html e app/src/main/assets/quotes.json,
  aumentar versionCode e versionName em app/build.gradle.kts (ex.: 2.1.0)
  e clicar novamente em Build APK(s).
