import type { HarnnessClient } from "@harnness/sdk-vite-jsx";
import type { AuthCredentials, AuthTokens } from "./authentication.types";

export function signup(
  client: HarnnessClient,
  credentials: AuthCredentials,
): Promise<AuthTokens> {
  return client.authenticate("/auth/register", credentials) as Promise<AuthTokens>;
}
