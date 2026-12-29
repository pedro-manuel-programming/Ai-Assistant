# ChatGPT plan provider

This uses [Sign in with ChatGPT](https://developers.openai.com/siwc/token-sharing-open-source/)
for local, open-source deployments. For paid or remotely hosted services, check
[OpenAI's access requirements](https://openai.com/form/sign-in-with-chatgpt-interest/) first.
Run one trusted backend instance per installation. Do not expose this development
service to the public internet. Use a strong private `AUTH_JWT_SECRET`.

## Connect

Use the Harnness access token for all requests below. Only the browser callback is public.
Start the login from the same machine that runs Docker:

```sh
curl -X POST -H "Authorization: Bearer $HARNNESS_TOKEN" http://localhost:8081/llm/chatgpt/login
```

Open the returned `authorizationUrl` in your browser and approve ChatGPT plan usage.
Only open a URL from your own login request. The callback is
`http://127.0.0.1:8081/auth/chatgpt/callback`. The state is single-use and expires
in ten minutes. Starting another login for this user replaces the pending attempt.
For non-Docker installs, `harnness.chatgpt.port` defaults to the server port.

```sh
curl -H "Authorization: Bearer $HARNNESS_TOKEN" http://localhost:8081/llm/chatgpt/status
curl -H "Authorization: Bearer $HARNNESS_TOKEN" 'http://localhost:8081/llm/listModels?path=chatgpt/openai'
```

Status reports locally stored sign-in state, not a live entitlement check.
Set `MODEL` to an `id` returned by the catalog and send a text request:

```sh
curl -N -G -H "Authorization: Bearer $HARNNESS_TOKEN" http://localhost:8081/llm/userCall \
  --data-urlencode 'path=chatgpt/openai' --data-urlencode "model=$MODEL" \
  --data-urlencode 'userPrompt=Say hello'
```

For an existing chat pass `profile`, `chatId`, and `filters=full-chat` as usual.
This sends the conversation history to OpenAI. This provider is text-only and
does not call tools, accept uploads, or invoke OpenRouter pruning. It reports
tokens, not a dollar price. Check [ChatGPT usage](https://chatgpt.com/settings/usage)
for limits and credit settings. No OpenRouter API key is needed for this path.

## Disconnect

```sh
curl -X DELETE -H "Authorization: Bearer $HARNNESS_TOKEN" http://localhost:8081/llm/chatgpt/session
```

If `remoteRevocationConfirmed` is false, disconnect Harnness in ChatGPT settings too.
One ChatGPT account/workspace registration is bound to each Harnness user. Logout
removes local tokens but keeps the registration for the same identity on reconnect.
The `chatgpt-sessions` volume (native default `~/.config/harnness/chatgpt`) contains
the host ID and owner-only session files. They contain unencrypted renewable tokens.
Protect the volume and backups; do not share it between hosts or reuse it with a
different user database. This implementation is for POSIX hosts or Docker.
