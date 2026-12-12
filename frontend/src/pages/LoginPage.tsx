import { useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import LoginIcon from '@mui/icons-material/Login';
import { useAuth } from '../lib/auth';

const DEMO_ACCOUNTS = [
  { label: 'HR', email: 'hr@directum.ru' },
  { label: 'Руководитель', email: 'manager@directum.ru' },
  { label: 'Сотрудник', email: 'ivanov@directum.ru' },
];

export const LoginPage = () => {
  const navigate = useNavigate();
  const { login } = useAuth();
  const [email, setEmail] = useState('hr@directum.ru');
  const [password, setPassword] = useState('Password123!');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const user = await login(email, password);
      navigate(user.role === 'EMPLOYEE' ? '/my' : '/surveys', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось выполнить вход');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Box
      sx={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        background: 'linear-gradient(135deg, #EEF2FF 0%, #F8FAFC 60%, #E0F2FE 100%)',
        p: 3,
      }}
    >
      <Paper elevation={6} sx={{ width: '100%', maxWidth: 440, p: 4, borderRadius: 3 }}>
        <Typography variant="h4" sx={{ fontWeight: 'bold' }}>Directum</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
          Прототип системы внутренних опросов
        </Typography>

        <form onSubmit={submit}>
          <Stack spacing={2}>
            <TextField
              label="Email"
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
              fullWidth
            />
            <TextField
              label="Пароль"
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
              fullWidth
            />
            {error && <Alert severity="error">{error}</Alert>}
            <Button
              type="submit"
              variant="contained"
              size="large"
              startIcon={loading ? <CircularProgress size={20} color="inherit" /> : <LoginIcon />}
              disabled={loading}
            >
              Войти
            </Button>
          </Stack>
        </form>

        <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 3, mb: 1 }}>
          Демо-доступы (пароль Password123!):
        </Typography>
        <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }}>
          {DEMO_ACCOUNTS.map((account) => (
            <Chip
              key={account.email}
              label={account.label}
              variant={email === account.email ? 'filled' : 'outlined'}
              onClick={() => {
                setEmail(account.email);
                setPassword('Password123!');
              }}
            />
          ))}
        </Stack>
      </Paper>
    </Box>
  );
};
