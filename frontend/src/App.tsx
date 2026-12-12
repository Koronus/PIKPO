import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import type { ReactNode } from 'react';
import { Box, CircularProgress } from '@mui/material';
import { Layout } from './components/Layout';
import { AuthProvider, useAuth } from './lib/auth';
import type { Role } from './lib/api';
import { LoginPage } from './pages/LoginPage';
import { SurveysPage } from './pages/SurveysPage';
import { CreateSurveyPage } from './pages/CreateSurveyPage';
import { ResultsPage } from './pages/ResultsPage';
import { TemplatesPage } from './pages/TemplatesPage';
import { SettingsPage } from './pages/SettingsPage';
import { EmployeesPage } from './pages/EmployeesPage';
import { MySurveysPage } from './pages/MySurveysPage';
import { TakeSurveyPage } from './pages/TakeSurveyPage';

function RequireAuth({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  if (loading) {
    return (
      <Box sx={{ display: 'flex', height: '100vh', alignItems: 'center', justifyContent: 'center' }}>
        <CircularProgress />
      </Box>
    );
  }
  if (!user) return <Navigate to="/login" replace />;
  return <>{children}</>;
}

function RequireRole({ roles, children }: { roles: Role[]; children: ReactNode }) {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  if (!roles.includes(user.role)) return <Navigate to="/" replace />;
  return <>{children}</>;
}

function HomeRedirect() {
  const { user } = useAuth();
  return <Navigate to={user?.role === 'EMPLOYEE' ? '/my' : '/surveys'} replace />;
}

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/take/:token" element={<TakeSurveyPage />} />

          <Route
            path="/"
            element={
              <RequireAuth>
                <Layout />
              </RequireAuth>
            }
          >
            <Route index element={<HomeRedirect />} />
            <Route
              path="surveys"
              element={
                <RequireRole roles={['HR', 'MANAGER']}>
                  <SurveysPage />
                </RequireRole>
              }
            />
            <Route
              path="surveys/new"
              element={
                <RequireRole roles={['HR', 'MANAGER']}>
                  <CreateSurveyPage />
                </RequireRole>
              }
            />
            <Route
              path="templates"
              element={
                <RequireRole roles={['HR', 'MANAGER']}>
                  <TemplatesPage />
                </RequireRole>
              }
            />
            <Route
              path="employees"
              element={
                <RequireRole roles={['HR', 'MANAGER']}>
                  <EmployeesPage />
                </RequireRole>
              }
            />
            <Route
              path="results"
              element={
                <RequireRole roles={['HR', 'MANAGER']}>
                  <ResultsPage />
                </RequireRole>
              }
            />
            <Route
              path="settings"
              element={
                <RequireRole roles={['HR']}>
                  <SettingsPage />
                </RequireRole>
              }
            />
            <Route path="my" element={<MySurveysPage />} />
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
