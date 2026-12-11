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
  production: true,
  cognitoDomain: 'https://pedidos360-prod.auth.us-east-1.amazoncognito.com',
  cognitoIssuer: 'https://cognito-idp.us-east-1.amazonaws.com/us-east-1_XXXXXXXXX',
  clientId: 'xxxxxxxxxxxxxxxxxxxxxxxxxx',
  redirectUri: 'https://app.pedidos360.example.com/auth/callback',
  postLogoutRedirectUri: 'https://app.pedidos360.example.com/login',
  apiBaseUrl: 'https://xxxxxxxxxx.execute-api.us-east-1.amazonaws.com',
};
