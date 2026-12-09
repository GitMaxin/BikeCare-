# BikeCare — Suporte & Privacidade

**BikeCare** é um aplicativo Android em Kotlin + Jetpack Compose para ciclistas acompanharem a saúde e o desgaste de componentes de suas bicicletas, histórico de manutenções, gastos e sincronização opcional de quilometragem com o Strava.

---

## Suporte aos Usuários

Precisa de ajuda com sua conta, sincronização com o Strava ou registro de componentes?

- Abra uma **Issue** aqui no repositório do GitHub descrevendo sua dúvida ou problema.
- Para desconectar sua conta do Strava a qualquer momento:
  1. No app **BikeCare**, toque no card do Strava na tela inicial e selecione **Desconectar**; ou
  2. Acesse [strava.com/settings/apps](https://www.strava.com/settings/apps) e revogue o acesso do aplicativo **BikeCare**.

---

## Integração com a API do Strava e Política de Privacidade

### Dados coletados e finalidade
- **Conta Google (Firebase Authentication):** usada exclusivamente para autenticar o usuário e isolar seus dados na nuvem (Firestore).
- **Strava (`read`, `profile:read_all`):** quando você escolhe conectar sua conta do Strava, o BikeCare lê apenas a lista de bicicletas cadastradas no seu perfil (`GET /api/v3/athlete` — nome do equipamento, marca/modelo e distância total acumulada) para importar suas bikes e manter a quilometragem atualizada no cálculo de desgaste das peças.

### Armazenamento, segurança e compartilhamento
- Todos os dados de bicicletas, componentes e manutenções são armazenados de forma privada por usuário (`users/{userId}/...`), protegidos pelas regras de segurança do Cloud Firestore.
- Os tokens OAuth do Strava ficam armazenados localmente no dispositivo por usuário autenticado (`DataStore`) e são removidos imediatamente ao clicar em **Desconectar**.
- **O BikeCare não vende, não aluga, não compartilha dados de atletas com terceiros e não utiliza dados da API do Strava para treinar modelos de inteligência artificial ou aprendizado de máquina.**

### Powered by Strava
A sincronização de bicicletas e quilometragem utiliza a API oficial do Strava de acordo com os termos e diretrizes de marca do Strava.
