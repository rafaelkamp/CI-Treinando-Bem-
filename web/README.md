# Treinando Bem Web

Aplicação web responsiva para autenticação Google e gestão de alunos, agenda, financeiro, comandas, treinos, avaliações e permissões. Ela usa o mesmo projeto Firebase, banco Firestore nomeado e estrutura de coleções do app Android.

## Configuração local

1. No Firebase Console, registre um aplicativo Web no projeto `gen-lang-client-0263030068`.
2. Ative Google em **Authentication → Sign-in method** e inclua o domínio local e os domínios de Hosting em **Authorized domains**.
3. Copie `.env.example` para `.env` e preencha `VITE_FIREBASE_API_KEY` e `VITE_FIREBASE_APP_ID` com os valores do app Web. Mantenha o ID do banco Firestore configurado no exemplo.
4. Execute:

```sh
npm ci
npm run dev
```

O Firebase Web config é público por natureza; as permissões e o acesso aos dados continuam protegidos por `firestore.rules`. Nunca coloque uma chave JSON de service account ou outra credencial administrativa em variáveis `VITE_*`.

## Firebase Hosting via GitHub Actions

O modelo `docs/github-actions-firebase-hosting.yml` verifica lint e build em pull requests e publica no canal live quando é instalado em `main` ou executado manualmente nessa branch. Para ativá-lo, crie `.github/workflows/firebase-hosting.yml` pelo GitHub Actions e copie o conteúdo do modelo. Configure estas variáveis no repositório, em **Settings → Secrets and variables → Actions → Variables**:

- `VITE_FIREBASE_API_KEY`
- `VITE_FIREBASE_AUTH_DOMAIN`
- `VITE_FIREBASE_PROJECT_ID` (`gen-lang-client-0263030068`)
- `VITE_FIREBASE_APP_ID`

Cadastre `FIREBASE_SERVICE_ACCOUNT` em **Secrets** com o JSON de uma service account autorizada a publicar no Firebase Hosting. Não faça commit desse JSON. O diretório `web/dist` e o fallback SPA para `index.html` estão configurados em `firebase.json`.

Antes do primeiro deploy, confirme que o app Web foi registrado no projeto, Google Auth está habilitado, o domínio `*.web.app`/`*.firebaseapp.com` está autorizado e as regras `firestore.rules` estão publicadas no banco nomeado.
