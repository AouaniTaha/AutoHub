export type RoleName =
  | 'ADMIN'
  | 'GARAGE'
  | 'MECHANIC'
  | 'BUYER'
  | 'SELLER'
  | 'CUSTOMER'
  | 'USER'
  | 'SHOP';

export interface JwtPayload {
  sub: string;
  preferred_username?: string;
  email?: string;
  given_name?: string;
  family_name?: string;
  name?: string;
  exp?: number;
  iat?: number;
  iss?: string;
  realm_access?: {
    roles?: string[];
  };
  resource_access?: Record<string, { roles?: string[] }>;
}

export interface AuthUser {
  id: string; // Keycloak UUID (sub)
  username: string;
  email: string;
  firstName: string;
  lastName: string;
  fullName: string;
  roles: RoleName[];
}

export interface AuthSession {
  accessToken: string;
  refreshToken?: string;
  expiresAt: number; // Unix ms
  user: AuthUser;
}

export interface LoginCredentials {
  username: string;
  password: string;
}

export interface TokenResponse {
  access_token: string;
  refresh_token?: string;
  expires_in: number;
  refresh_expires_in?: number;
  token_type: string;
}
