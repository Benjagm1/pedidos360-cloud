export interface AppEnvironment {
  production: boolean;
  cognitoDomain: string;
  cognitoIssuer: string;
  clientId: string;
  redirectUri: string;
  postLogoutRedirectUri: string;
  apiBaseUrl: string;
}

export const environment: AppEnvironment = {
  production: false,
  cognitoDomain: 'https://pedidos360-dev.auth.us-east-1.amazoncognito.com',
  cognitoIssuer: 'https://cognito-idp.us-east-1.amazonaws.com/us-east-1_XXXXXXXXX',
  clientId: 'xxxxxxxxxxxxxxxxxxxxxxxxxx',
  redirectUri: 'http://localhost:4200/auth/callback',
  postLogoutRedirectUri: 'http://localhost:4200/login',
  apiBaseUrl: 'http://localhost:8080',
};
