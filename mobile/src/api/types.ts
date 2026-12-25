/** Formatos que o servidor devolve (os mesmos usados pelo app Android). */
export type User = {
  id: string;
  email: string;
  name?: string | null;
  avatar_url?: string | null;
  bio?: string | null;
  onboarding_completed?: boolean | null;
};

export type Session = { access_token: string; refresh_token: string };

export type AuthData = { user: User; session: Session };
