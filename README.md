# Turno Seguro

Projeto 2 · Checklist Pré-Turno

**Equipe:** Danilo, Enzo, Fabiano e Guilherme  
**Turma:** ADS, Turma A, 4º semestre, noturno · SENAI Armando de Arruda Pereira

O Turno Seguro é um aplicativo acadêmico de inspeção antes do início da operação. A proposta é registrar o checklist por máquina e informar ao supervisor quando uma não conformidade crítica exige o bloqueio no sistema.

## O problema

Antes de ligar uma prensa ou um torno, o operador deveria conferir proteções, botão de emergência e vazamentos. No papel, a folha fica pendurada na máquina, é preenchida com o mesmo X todo dia e ninguém olha. O Turno Seguro transforma uma resposta "não conforme" numa consequência real: se um item crítico falha, a máquina fica bloqueada no sistema até o supervisor liberar com uma justificativa.

## Perfis

| Perfil | O que faz no app |
|---|---|
| Operador | Escolhe a máquina, responde ao checklist e envia a inspeção |
| Supervisor | Cadastra os modelos de checklist, acompanha o painel do dia, consulta o histórico e desbloqueia máquinas com justificativa |
| Administrador | Cadastra tipos e máquinas, arquiva máquinas e questionários, aprova solicitações e gerencia o acesso ao app |

O campo `perfil` no documento `usuarios/{uid}` define o acesso. A equipe provisiona o primeiro Administrador pelo console do Firebase. Pelo app, o Administrador pode aprovar novos Operadores e Supervisores após a confirmação de e-mail.

## Contas de teste

| Perfil | E-mail |
|---|---|
| Supervisor | `ciclanosupervisor@exemplo.com` |
| Operador | `fulano.operador@exemplo.com` |

As senhas de demonstração são passadas ao professor e ao grupo por um canal privado e não ficam no repositório.

## Telas

Prints feitos no APK de debug 0.1.0, num Android 13 (Pixel 7). Cada história guarda as suas evidências em [`DOCS/evidencias`](DOCS/evidencias).

| Tela | Print |
|---|---|
| Login e cadastro | <img src="DOCS/evidencias/c1-c2/a1-email-invalido.png" width="200" alt="Criar conta com e-mail inválido"> |
| Cadastro de modelo (supervisor) | <img src="DOCS/evidencias/c1-c2/b3-modelo-preenchido.png" width="200" alt="Cadastro do modelo torno"> |
| Checklist da máquina (operador) | <img src="DOCS/evidencias/c1-c2/c2-formulario.png" width="200" alt="Checklist da Torno 01"> |
| Observação obrigatória | <img src="DOCS/evidencias/c1-c2/c5-rotacao-formulario.png" width="320" alt="Item não conforme com observação"> |
| Painel do dia (supervisor) | <img src="DOCS/evidencias/prensa%20bloqueada.jpeg" width="200" alt="Painel diário com a prensa bloqueada"> |
| Histórico da máquina | <img src="DOCS/evidencias/historico%20de%20prensa.jpeg" width="200" alt="Histórico de inspeções da prensa"> |
| Desbloqueio com justificativa | [Vídeo da liberação justificada](DOCS/evidencias/c4/C4-04-liberacao-justificada.mp4) |

## Entrega

- [APK de debug 0.2.0](https://github.com/doomzyangek/Checklist-Turno-Seguro/releases/tag/v0.2.0)
- [Slides em PDF](DOCS/Slides_Turno_Seguro.pdf) e [roteiro da demonstração](DOCS/Roteiro_Demonstracao.md)
- [Checklist CORE e núcleo comum](DOCS/Checklist_CORE_e_Nucleo_Comum.docx)
- [Vídeo da demonstração no Drive](https://drive.google.com/file/d/16439u6AM0k3KFwrzv7Z5WX9jCPahxUkG/view)
- [Quadro CORE no GitHub Projects](https://github.com/users/doomzyangek/projects/1/views/2)

## Desenvolvimento local

1. Configure um JDK 17 e o Android SDK com a plataforma Android 36. É possível usar o Android Studio ou as ferramentas de linha de comando do Android SDK.
2. No Firebase, registre um aplicativo Android com o identificador `br.com.turnoseguro.app` e coloque o arquivo de configuração em `app/google-services.json`. Esse arquivo fica fora do Git.
3. Abra a raiz deste projeto no Android Studio para sincronizar o Gradle ou execute `./gradlew assembleDebug` no Linux/macOS (`gradlew.bat assembleDebug` no Windows).

Para compilar sem Android Studio, use as ferramentas de linha de comando do SDK. Com `JAVA_HOME` apontando para o JDK 17 e `ANDROID_HOME` para o SDK, execute `sdkmanager --licenses`, depois `sdkmanager "platforms;android-36" "build-tools;35.0.0" "platform-tools"` e `./gradlew assembleDebug`. O APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

Para instalar o APK, copie o arquivo para um celular Android 8.0 ou superior e abra-o pelo gerenciador de arquivos. Se o Android solicitar, autorize a instalação de apps por essa origem.

## Configurar o Firebase

1. No console do projeto associado ao arquivo de configuração, ative **Authentication → Método de login → E-mail/senha**.
2. Crie um banco **Cloud Firestore**. Na aba **Regras** do projeto associado ao APK, publique o conteúdo completo de `firestore.rules` da mesma versão. Para o grupo que já usa Firebase CLI, a alternativa é `firebase deploy --only firestore:rules --project ID_DO_PROJETO`. A gestão de máquinas e a aprovação de contas da versão 0.2.0 dependem dessas regras.
3. Cadastre duas contas de teste, pelo aplicativo ou pelo console do Authentication. Copie o UID de cada uma e crie no Firestore um documento `usuarios/{uid}`. Adicione o campo de texto `perfil`, com valor `operador` numa conta e `supervisor` na outra. Use senhas exclusivas de demonstração e compartilhe as credenciais de teste com o grupo por um canal privado.
4. Para testar o painel administrativo, crie uma conta dedicada em **Authentication → Usuários**. Em **Firestore → Dados → usuarios**, use o UID dessa conta como ID do documento e defina `perfil` como a string `administrador`. Entre no APK 0.2.0 com o e-mail e a senha dessa conta. Esse primeiro Administrador é ativado pelo documento de perfil.

## Roteiro de teste do acesso

1. Rode o app num emulador ou em um aparelho com Android 8.0 (API 26) ou superior e conexão à internet. Para o aparelho físico, use a opção **Run** do Android Studio com depuração USB ou instale o APK de debug.
2. Em **Criar conta**, tente enviar com e-mail inválido e senha curta. Confira as mensagens em português. Digite os dados e gire a tela para conferir se a edição foi preservada.
3. Crie uma conta sem documento de perfil usando um e-mail acessível. Abra o link de confirmação recebido e volte ao app. Em **Verificar situação**, confira **Aguardando aprovação**. No painel do Administrador, aprove a solicitação como Operador ou Supervisor e confira a mudança na conta solicitante.
4. Entre com as contas de operador e supervisor, confira os rótulos e feche e reabra o aplicativo para conferir a sessão. Use **Sair** e confirme o retorno ao formulário.

## Estado atual

O app inclui login, gestão de contas, cadastro de máquinas e questionários, envio da inspeção, desbloqueio com justificativa, painel diário do Supervisor e histórico por máquina. A versão 0.2.0 inclui o painel do Administrador e o fluxo de aprovação de contas.

O [checklist de requisitos](DOCS/Checklist_CORE_e_Nucleo_Comum.docx) registra o que falta validar. As [histórias CORE](DOCS/Historias_CORE.md) trazem os critérios de aceite para o teste e para as issues do GitHub Projects.

## Preparar e testar um checklist

1. Entre como Administrador, abra **Máquinas e questionários**, crie o tipo `prensa` e cadastre **Prensa 01** nesse tipo.
2. Entre como Supervisor e cadastre o modelo `prensa` com pelo menos um item. Marque, por exemplo, “Botão de emergência funciona” como crítico. Cada tipo tem um questionário ativo de até 10 itens.
3. Entre como Operador, selecione **Prensa 01** e envie um checklist com todos os itens conformes. Confira se a confirmação indica que a máquina foi liberada.
4. Faça outra inspeção. Marque um item crítico como **Não conforme** e tente enviar sem observação. Depois escreva a observação, gire a tela para conferir o rascunho, responda aos itens restantes e toque em **Enviar inspeção**. A máquina deve aparecer como bloqueada. O operador precisa aguardar a liberação para fazer outra inspeção.
5. Entre como Supervisor, selecione **Prensa 01** no painel diário e toque em **Desbloquear máquina**. Confira que a tela exige uma justificativa. Depois confirme o desbloqueio e confira o registro na coleção `liberacoes`. A inspeção original permanece em `inspecoes`.

A inspeção e o status são gravados na mesma transação do Firestore. O desbloqueio também grava a mudança de status e seu registro de auditoria juntos. Os fluxos de envio e desbloqueio precisam de conexão. Para testá-los, publique a versão atual de `firestore.rules` no console antes de rodar o app.

## Configurar e testar o painel e o histórico

1. No **Firestore → Índices**, crie um índice composto para a coleção `inspecoes`, com escopo **Coleção**. Adicione `maquinaId` em ordem ascendente e `data` em ordem descendente. Aguarde o índice ficar pronto. Com Firebase CLI, é possível publicar regras e índice juntos com `firebase deploy --only firestore:rules,firestore:indexes --project ID_DO_PROJETO`.
2. Deixe o painel do Supervisor aberto enquanto usa a conta de Operador em outro aparelho. Confira a mudança automática de **Sem inspeção** para **Liberada** após um checklist conforme e para **Bloqueada** após uma não conformidade crítica.
3. Selecione a máquina no painel e confira o e-mail do operador, a data e o resultado de cada inspeção, da mais recente para a mais antiga. O histórico carrega 30 registros por vez e permite mostrar mais quando houver.

O painel usa o dia de São Paulo. Um bloqueio permanece visível mesmo quando vem de uma inspeção de outro dia. Se essa máquina for desbloqueada sem ter sido inspecionada hoje, ela aparece como **Sem inspeção**.
