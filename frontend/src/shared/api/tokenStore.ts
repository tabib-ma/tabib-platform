/**
 * Jeton d'accès gardé en mémoire uniquement (jamais localStorage ni sessionStorage).
 * Le jeton de rafraîchissement vit dans un cookie HttpOnly posé par la passerelle.
 */
let accessToken: string | null = null;

export const tokenStore = {
  get(): string | null {
    return accessToken;
  },
  set(token: string): void {
    accessToken = token;
  },
  clear(): void {
    accessToken = null;
  },
};
