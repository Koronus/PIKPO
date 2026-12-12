import { createContext, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { api, tokenStore } from './api';
import type { LoginResponse, Role } from './api';

export interface AuthUser {
  id: string;
  email: string;
  fullName: string;
  role: Role;
}

interface AuthContextValue {
  user: AuthUser | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<AuthUser>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function toUser(login: LoginResponse): AuthUser {
  return {
    id: login.userId,
    email: login.email,
    fullName: login.fullName,
    role: login.role,
  };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(() => {
    const raw = localStorage.getItem('directum.user');
    return raw ? (JSON.parse(raw) as AuthUser) : null;
  });
  const [loading, setLoading] = useState(Boolean(tokenStore.get()));

  useEffect(() => {
    if (!tokenStore.get()) return;
    api
      .me()
      .then((me) => {
        const next = { id: me.id, email: me.email, fullName: me.fullName, role: me.role };
        setUser(next);
        localStorage.setItem('directum.user', JSON.stringify(next));
      })
      .catch(() => {
        tokenStore.clear();
        localStorage.removeItem('directum.user');
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      loading,
      login: async (email, password) => {
        const response = await api.login(email, password);
        tokenStore.set(response.token);
        const next = toUser(response);
        localStorage.setItem('directum.user', JSON.stringify(next));
        setUser(next);
        return next;
      },
      logout: () => {
        tokenStore.clear();
        localStorage.removeItem('directum.user');
        setUser(null);
      },
    }),
    [user, loading],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}
