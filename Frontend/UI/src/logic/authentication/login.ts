import type { HarnnessClient } from "@harnness/sdk-vite-jsx";
import type { AuthCredentials, AuthTokens } from "./authentication.types";

export function login(
  client: HarnnessClient,
  credentials: AuthCredentials,
): Promise<AuthTokens> {
  return client.authenticate("/auth/login", credentials) as Promise<AuthTokens>;
}
