export const APP_CONFIG = {
  gatewayUrl: (import.meta.env.VITE_GATEWAY_URL as string | undefined) || 'http://localhost:8090',
  keycloakUrl: (import.meta.env.VITE_KEYCLOAK_URL as string | undefined) || 'http://localhost:8180',
  keycloakRealm: (import.meta.env.VITE_KEYCLOAK_REALM as string | undefined) || 'autohub',
  keycloakClientId: (import.meta.env.VITE_KEYCLOAK_CLIENT_ID as string | undefined) || 'autohub-client',
  eureka1Url: 'http://localhost:8761',
  eureka2Url: 'http://localhost:8762',
  rabbitmqUrl: 'http://localhost:15672',
};

export const OIDC_URLS = {
  token: `${APP_CONFIG.keycloakUrl}/realms/${APP_CONFIG.keycloakRealm}/protocol/openid-connect/token`,
  logout: `${APP_CONFIG.keycloakUrl}/realms/${APP_CONFIG.keycloakRealm}/protocol/openid-connect/logout`,
  auth: `${APP_CONFIG.keycloakUrl}/realms/${APP_CONFIG.keycloakRealm}/protocol/openid-connect/auth`,
  registrations: `${APP_CONFIG.keycloakUrl}/realms/${APP_CONFIG.keycloakRealm}/protocol/openid-connect/registrations`,
  userinfo: `${APP_CONFIG.keycloakUrl}/realms/${APP_CONFIG.keycloakRealm}/protocol/openid-connect/userinfo`,
  account: `${APP_CONFIG.keycloakUrl}/realms/${APP_CONFIG.keycloakRealm}/account`,
};
