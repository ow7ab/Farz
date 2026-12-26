import React from 'react';
import { AppProvider, useApp } from './context/AppContext';
import { AppShell } from './components/AppShell';
import { ToastHost } from './components/ToastHost';
import { DashboardScreen } from './screens/DashboardScreen';
import { ImageLibraryScreen } from './screens/ImageLibraryScreen';
import { CategoriesScreen } from './screens/CategoriesScreen';
import { AddTemplateScreen } from './screens/AddTemplateScreen';
import { RecognitionResultsScreen } from './screens/RecognitionResultsScreen';
import { BankingNotificationsScreen } from './screens/BankingNotificationsScreen';
import { BankDetailsScreen } from './screens/BankDetailsScreen';
import { TransactionDetailsScreen } from './screens/TransactionDetailsScreen';
import { GlobalSearchScreen } from './screens/GlobalSearchScreen';
import { RecycleBinScreen } from './screens/RecycleBinScreen';
import { ScanHistoryScreen } from './screens/ScanHistoryScreen';
import { OnboardingScreen, PermissionsScreen } from './screens/OnboardingPermissionsScreen';
import { SettingsScreen } from './screens/SettingsScreen';

class ErrorBoundary extends React.Component<
  { children: React.ReactNode },
  { hasError: boolean; message: string }
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error: Error) {
    return { hasError: true, message: error?.message || 'Unexpected rendering error' };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="flex min-h-screen items-center justify-center bg-[#F6F7F9] p-6 text-slate-900 dark:bg-[#0B0F17] dark:text-slate-100">
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 text-center shadow-sm dark:border-slate-800 dark:bg-slate-900">
            <h1 className="text-lg font-semibold">Something went wrong</h1>
            <p className="mt-2 text-sm text-slate-600 dark:text-slate-400">
              {this.state.message}
            </p>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="mt-5 min-h-[40px] rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800"
            >
              Reload Workspace
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}

const ScreenRouter: React.FC = () => {
  const { activeScreen, ready } = useApp();

  if (!ready) {
    return (
      <div className="flex min-h-[60vh] items-center justify-center">
        <div className="text-sm text-slate-500 dark:text-slate-400">
          Loading local VaultLens database...
        </div>
      </div>
    );
  }

  switch (activeScreen) {
    case 'dashboard':
      return <DashboardScreen />;
    case 'images':
      return <ImageLibraryScreen />;
    case 'categories':
      return <CategoriesScreen />;
    case 'add-template':
      return <AddTemplateScreen />;
    case 'recognition-results':
      return <RecognitionResultsScreen />;
    case 'notifications':
      return <BankingNotificationsScreen />;
    case 'bank-details':
      return <BankDetailsScreen />;
    case 'transaction-details':
      return <TransactionDetailsScreen />;
    case 'search':
      return <GlobalSearchScreen />;
    case 'recycle-bin':
      return <RecycleBinScreen />;
    case 'scan-history':
      return <ScanHistoryScreen />;
    case 'onboarding':
      return <OnboardingScreen />;
    case 'permissions':
      return <PermissionsScreen />;
    case 'settings':
      return <SettingsScreen />;
    default:
      return <DashboardScreen />;
  }
};

export default function App() {
  return (
    <ErrorBoundary>
      <AppProvider>
        <AppShell>
          <ScreenRouter />
        </AppShell>
        <ToastHost />
      </AppProvider>
    </ErrorBoundary>
  );
}
