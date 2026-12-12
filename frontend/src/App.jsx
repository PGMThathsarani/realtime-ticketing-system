import { useEffect, useState } from 'react';
import { api } from './api';
import { clearAuth, loadAuth, saveAuth } from './auth';
import AuthPage from './components/AuthPage';
import Dashboard from './components/Dashboard';

/** Shows the login/register page, or the dashboard once logged in. */
export default function App() {
  const [auth, setAuth] = useState(() => loadAuth());
  const [notice, setNotice] = useState('');

  useEffect(() => {
    const onExpired = () => {
      clearAuth();
      setAuth(null);
      setNotice('Your login expired. Please log in again.');
    };
    window.addEventListener('auth:expired', onExpired);
    return () => window.removeEventListener('auth:expired', onExpired);
  }, []);

  const handleLoggedIn = (result) => {
    saveAuth(result);
    setAuth(result);
    setNotice('');
  };

  const handleLogout = async () => {
    try {
      await api.logout();
    } catch {
      // ignore - we log out locally anyway
    }
    clearAuth();
    setAuth(null);
  };

  if (!auth) {
    return <AuthPage onLoggedIn={handleLoggedIn} notice={notice} />;
  }
  return <Dashboard user={auth.user} onLogout={handleLogout} />;
}
