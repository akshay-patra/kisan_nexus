/**
 * Strictly memory-only store for short-lived ACCESS JWTs.
 * Never persists tokens to localStorage, sessionStorage, URLs, or JS-readable cookies.
 */
class InMemoryTokenStore {
  private accessToken: string | null = null;

  getAccessToken(): string | null {
    return this.accessToken;
  }

  setAccessToken(token: string | null): void {
    this.accessToken = token && token.trim() ? token.trim() : null;
  }

  clear(): void {
    this.accessToken = null;
  }
}

export const tokenStore = new InMemoryTokenStore();

export function createInMemoryTokenStore(): InMemoryTokenStore {
  return new InMemoryTokenStore();
}
