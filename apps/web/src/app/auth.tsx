import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { restoreSession, type MemexUser } from './api';

interface AuthState {
  user: MemexUser | null;
  loading: boolean;
  setUser: (user: MemexUser | null) => void;
}

const AuthContext = createContext<AuthState>({ user: null, loading: true, setUser: () => undefined });

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<MemexUser | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    restoreSession()
      .then(setUser)
      .finally(() => setLoading(false));
  }, []);

  return <AuthContext.Provider value={{ user, loading, setUser }}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
