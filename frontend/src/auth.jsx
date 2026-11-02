import { createContext, useContext, useMemo, useState } from "react";
import { clearSession, readUser, setSession } from "./api";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readUser());

  const value = useMemo(
    () => ({
      user,
      login: (token, nextUser) => {
        setSession(token, nextUser);
        setUser(nextUser);
      },
      logout: () => {
        clearSession();
        setUser(null);
      },
    }),
    [user]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
