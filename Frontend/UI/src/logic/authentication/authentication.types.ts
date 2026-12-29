export interface AuthCredentials {
  email: string;
  password: string;
}

export interface AuthTokens {
  tokenType: string;
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
}

export interface AuthIdentity {
  id: number;
  email?: string;
}

export interface AuthSession extends AuthTokens {
  identity: AuthIdentity | null;
}
