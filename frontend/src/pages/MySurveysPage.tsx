import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import PlayArrowIcon from '@mui/icons-material/PlayArrow';
import { api, formatDate } from '../lib/api';
import type { MyInvitation } from '../lib/api';

const STATUS_LABELS: Record<string, string> = {
  INVITED: 'Приглашение',
  SENT: 'Отправлено',
  REMINDED: 'Напоминание',
  COMPLETED: 'Завершено',
  EXPIRED: 'Просрочено',
};

export const MySurveysPage = () => {
  const navigate = useNavigate();
  const [invitations, setInvitations] = useState<MyInvitation[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api
      .myHistory()
      .then(setInvitations)
      .catch((err) => setError(err instanceof Error ? err.message : 'Не удалось загрузить опросы'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <>
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 4, justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <Box>
          <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Мои опросы</Typography>
          <Typography variant="body2" color="text.secondary">Опросы, в которых вы участвуете</Typography>
        </Box>
        <Button variant="contained" startIcon={<AddIcon />} onClick={() => navigate('/surveys/new')}>
          Создать опрос
        </Button>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
        <Table>
          <TableHead>
            <TableRow>
              <TableCell>Опрос</TableCell>
              <TableCell>Окончание</TableCell>
              <TableCell>Статус</TableCell>
              <TableCell align="right">Действие</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={4} align="center" sx={{ py: 6 }}><CircularProgress size={28} /></TableCell>
              </TableRow>
            ) : invitations.length === 0 ? (
              <TableRow>
                <TableCell colSpan={4} align="center" sx={{ py: 6, color: 'text.secondary' }}>
                  У вас пока нет приглашений
                </TableCell>
              </TableRow>
            ) : (
              invitations.map((invitation) => (
                <TableRow key={invitation.invitationId} hover>
                  <TableCell>
                    <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{invitation.surveyTitle}</Typography>
                  </TableCell>
                  <TableCell>{formatDate(invitation.endDate)}</TableCell>
                  <TableCell>
                    <Chip
                      size="small"
                      label={STATUS_LABELS[invitation.status] ?? invitation.status}
                      color={invitation.status === 'COMPLETED' ? 'success' : invitation.status === 'EXPIRED' ? 'error' : 'info'}
                    />
                  </TableCell>
                  <TableCell align="right">
                    <Stack direction="row" sx={{ justifyContent: 'flex-end' }}>
                      {invitation.status !== 'COMPLETED' && invitation.status !== 'EXPIRED' && (
                        <Button
                          size="small"
                          variant="contained"
                          startIcon={<PlayArrowIcon />}
                          onClick={() => navigate(`/take/${invitation.token}`)}
                        >
                          Пройти
                        </Button>
                      )}
                    </Stack>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </TableContainer>
    </>
  );
};
