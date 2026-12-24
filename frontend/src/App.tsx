import { useEffect } from 'react';
import { useAuthStore } from './store/authStore';
import { useTransferStore } from './store/transferStore';
import { useAuth } from './hooks/useAuth';
import { Navbar } from './components/common/Navbar';
import { Login } from './pages/Login';
import { ConnectAccounts } from './pages/ConnectAccounts';
import { SelectPlaylist } from './pages/SelectPlaylist';
import { TransferProgress } from './pages/TransferProgress';
import { TransferReport } from './pages/TransferReport';
import './App.css';

function Screens() {
  const { step, goTo } = useTransferStore();
  const { data, connected } = useAuth();

  // Returning users with linked accounts skip straight to choosing a playlist.
  useEffect(() => {
    if (data && step === 'connect' && connected.size > 0 && !sessionStorage.getItem('sb-seen-connect')) {
      sessionStorage.setItem('sb-seen-connect', '1');
      goTo('select');
    }
  }, [data, step, connected.size, goTo]);

  switch (step) {
    case 'connect':
      return <ConnectAccounts />;
    case 'select':
      return <SelectPlaylist />;
    case 'progress':
      return <TransferProgress />;
    case 'report':
      return <TransferReport />;
  }
}

export default function App() {
  const userId = useAuthStore((s) => s.userId);
  if (!userId) return <Login />;
  return (
    <>
      <Navbar />
      <Screens />
    </>
  );
}
