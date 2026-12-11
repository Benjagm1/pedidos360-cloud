export interface AppEnvironment {
  production: boolean;
  cognitoDomain: string;
  cognitoIssuer: string;
  clientId: string;
  redirectUri: string;
  postLogoutRedirectUri: string;
  apiBaseUrl: string;
}

const origin = typeof window !== 'undefined' ? window.location.origin : '';

export const environment: AppEnvironment = {
  production: true,
  cognitoDomain: 'https://us-east-1fuummxib0.auth.us-east-1.amazoncognito.com',
  cognitoIssuer: 'https://cognito-idp.us-east-1.amazonaws.com/us-east-1_FuummXiB0',
  clientId: 'b9tqj4uk0vdeuc65sng43enth',
  redirectUri: `${origin}/auth/callback`,
  postLogoutRedirectUri: `${origin}/login`,
  apiBaseUrl: 'https://ef1cojbt0m.execute-api.us-east-1.amazonaws.com',
};