import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  IconButton,
  MenuItem,
  Paper,
  Select,
  Snackbar,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import PlayArrowIcon from '@mui/icons-material/PlayArrow';
import BarChartIcon from '@mui/icons-material/BarChart';
import LinkIcon from '@mui/icons-material/Link';
import ContentCopyIcon from '@mui/icons-material/ContentCopy';
import { api, formatDate, STATUS_LABELS } from '../lib/api';
import type { ParticipantOption, EvaluatorCategory, Invitation, Survey, SurveyStatus } from '../lib/api';
import { useAuth } from '../lib/auth';

const STATUS_COLORS: Record<SurveyStatus, 'default' | 'info' | 'success' | 'warning' | 'error'> = {
  DRAFT: 'default',
  READY: 'info',
  ACTIVE: 'success',
  COMPLETED: 'warning',
  EXPIRED: 'error',
};

const CATEGORY_OPTIONS: { value: EvaluatorCategory; label: string }[] = [
  { value: 'SELF', label: 'Самооценка' },
  { value: 'MANAGER', label: 'Руководитель' },
  { value: 'PEER', label: 'Коллеги' },
  { value: 'SUBORDINATE', label: 'Подчинённые' },
];

export const SurveysPage = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [surveys, setSurveys] = useState<Survey[]>([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [launchTarget, setLaunchTarget] = useState<Survey | null>(null);
  const [linksTarget, setLinksTarget] = useState<Survey | null>(null);

  const load = useCallback(() => api.surveys()
    .then(setSurveys)
    .catch((err) => setError(err instanceof Error ? err.message : 'Не удалось загрузить опросы'))
    .finally(() => setLoading(false)), []);

  useEffect(() => {
    void load();
  }, [load]);

  const reload = () => {
    setLoading(true);
    setError(null);
    return load();
  };

  const filteredSurveys = useMemo(
    () => surveys.filter((survey) => survey.title.toLowerCase().includes(searchQuery.toLowerCase())),
    [surveys, searchQuery],
  );

  const remove = async (survey: Survey) => {
    if (!window.confirm(`Удалить опрос «${survey.title}»? Действие необратимо.`)) return;
    try {
      await api.deleteSurvey(survey.id);
      setNotice('Опрос удалён');
      await reload();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось удалить опрос');
    }
  };

  return (
    <>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', mb: 4 }}>
        <Box>
          <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Опросы</Typography>
          <Typography variant="body2" color="text.secondary">Управление внутренними опросами</Typography>
        </Box>
        <Button variant="contained" startIcon={<AddIcon />} onClick={() => navigate('/surveys/new')}>
          Создать опрос
        </Button>
      </Box>

      <Paper variant="outlined" sx={{ p: 2, mb: 3, borderRadius: 2 }}>
        <TextField
          size="small"
          fullWidth
          placeholder="Поиск по названию..."
          value={searchQuery}
          onChange={(event) => setSearchQuery(event.target.value)}
        />
      </Paper>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
        <Table>
          <TableHead>
            <TableRow>
              <TableCell>Название</TableCell>
              <TableCell>Статус</TableCell>
              <TableCell>Период</TableCell>
              <TableCell align="right">Приглашено</TableCell>
              <TableCell align="right">Завершили</TableCell>
              <TableCell align="right">Действия</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={6} align="center" sx={{ py: 6 }}>
                  <CircularProgress size={28} />
                </TableCell>
              </TableRow>
            ) : filteredSurveys.length === 0 ? (
              <TableRow>
                <TableCell colSpan={6} align="center" sx={{ py: 6, color: 'text.secondary' }}>
                  Опросов пока нет — создайте первый.
                </TableCell>
              </TableRow>
            ) : (
              filteredSurveys.map((survey) => (
                <TableRow key={survey.id} hover>
                  <TableCell>
                    <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{survey.title}</Typography>
                    <Typography variant="caption" color="text.secondary">
                      {survey.questionsCount} вопросов · автор {survey.authorName}
                      {survey.anonymous ? ' · анонимный' : ''}
                      {survey.is360 ? ' · 360°' : ''}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Chip size="small" label={STATUS_LABELS[survey.status]} color={STATUS_COLORS[survey.status]} />
                  </TableCell>
                  <TableCell>{formatDate(survey.startDate)} — {formatDate(survey.endDate)}</TableCell>
                  <TableCell align="right">{survey.invitedCount}</TableCell>
                  <TableCell align="right">{survey.completedCount}</TableCell>
                  <TableCell align="right">
                    <Stack direction="row" spacing={0.5} sx={{ justifyContent: 'flex-end' }}>
                      {(survey.status === 'DRAFT' || survey.status === 'READY') && (
                        <Tooltip title="Выбрать участников и запустить">
                          <Button
                            size="small"
                            variant="outlined"
                            startIcon={<PlayArrowIcon />}
                            onClick={() => setLaunchTarget(survey)}
                          >
                            Запустить
                          </Button>
                        </Tooltip>
                      )}
                      {survey.invitedCount > 0 && (
                        <Tooltip title="Ссылки для прохождения">
                          <IconButton size="small" onClick={() => setLinksTarget(survey)}>
                            <LinkIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      )}
                      {user?.role !== 'EMPLOYEE' && (
                        <Tooltip title="Результаты">
                          <IconButton size="small" onClick={() => navigate(`/results?survey=${survey.id}`)}>
                            <BarChartIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      )}
                      {user?.role === 'HR' && (
                        <Tooltip title="Удалить">
                          <IconButton size="small" color="error" onClick={() => void remove(survey)}>
                            <DeleteIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      )}
                    </Stack>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </TableContainer>

      {launchTarget && (
        <LaunchDialog
          survey={launchTarget}
          onClose={() => setLaunchTarget(null)}
          onLaunched={async (message) => {
            setLaunchTarget(null);
            setNotice(message);
            await reload();
          }}
        />
      )}

      {linksTarget && <LinksDialog survey={linksTarget} onClose={() => setLinksTarget(null)} />}

      <Snackbar
        open={Boolean(notice)}
        autoHideDuration={4000}
        onClose={() => setNotice(null)}
        message={notice}
      />
    </>
  );
};

function LaunchDialog({
  survey,
  onClose,
  onLaunched,
}: {
  survey: Survey;
  onClose: () => void;
  onLaunched: (message: string) => void;
}) {
  const { user } = useAuth();
  const canViewDirectory = user?.role === 'HR' || user?.role === 'MANAGER';
  const [employees, setEmployees] = useState<(ParticipantOption & { email?: string })[]>([]);
  const [selected, setSelected] = useState<Record<string, EvaluatorCategory>>({});
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const options = canViewDirectory
      ? api.employees().then((list) => list.filter((employee) => employee.active))
      : api.participants();
    options.then(setEmployees)
      .catch((err) => setError(err instanceof Error ? err.message : 'Не удалось загрузить сотрудников'))
      .finally(() => setLoading(false));
  }, [canViewDirectory]);

  const launch = async () => {
    const participants = Object.entries(selected).map(([employeeId, category]) => ({ employeeId, category }));
    if (participants.length === 0) {
      setError('Выберите хотя бы одного участника');
      return;
    }
    setSending(true);
    setError(null);
    try {
      const response = await api.launchSurvey(survey.id, participants, true);
      onLaunched(`Опрос запущен: создано приглашений — ${response.invitationsGenerated}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось запустить опрос');
    } finally {
      setSending(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>Запуск опроса «{survey.title}»</DialogTitle>
      <DialogContent dividers>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          Отметьте участников. Для каждого можно указать роль в оценке 360°.
        </Typography>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        {loading ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 4 }}><CircularProgress /></Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell padding="checkbox" />
                  <TableCell>Сотрудник</TableCell>
                  <TableCell>Подразделение</TableCell>
                  <TableCell>Категория</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {employees.map((employee) => {
                  const checked = employee.id in selected;
                  return (
                    <TableRow key={employee.id} hover>
                      <TableCell padding="checkbox">
                        <Checkbox
                          checked={checked}
                          onChange={(event) =>
                            setSelected((prev) => {
                              const next = { ...prev };
                              if (event.target.checked) next[employee.id] = 'PEER';
                              else delete next[employee.id];
                              return next;
                            })
                          }
                        />
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2">{employee.fullName}</Typography>
                        {employee.email && (
                          <Typography variant="caption" color="text.secondary">{employee.email}</Typography>
                        )}
                      </TableCell>
                      <TableCell>{employee.department ?? '—'}</TableCell>
                      <TableCell>
                        <FormControl size="small" sx={{ minWidth: 150 }} disabled={!checked}>
                          <Select
                            value={selected[employee.id] ?? 'PEER'}
                            onChange={(event) =>
                              setSelected((prev) => ({
                                ...prev,
                                [employee.id]: event.target.value as EvaluatorCategory,
                              }))
                            }
                          >
                            {CATEGORY_OPTIONS.map((option) => (
                              <MenuItem key={option.value} value={option.value}>{option.label}</MenuItem>
                            ))}
                          </Select>
                        </FormControl>
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Отмена</Button>
        <Button variant="contained" onClick={() => void launch()} disabled={sending || loading}>
          {sending ? 'Запускаем…' : 'Запустить и отправить приглашения'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}

function LinksDialog({ survey, onClose }: { survey: Survey; onClose: () => void }) {
  const [invitations, setInvitations] = useState<Invitation[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api
      .invitations(survey.id)
      .then(setInvitations)
      .finally(() => setLoading(false));
  }, [survey.id]);

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>Ссылки для прохождения</DialogTitle>
      <DialogContent dividers>
        {loading ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 4 }}><CircularProgress /></Box>
        ) : (
          <Stack spacing={1.5}>
            {invitations.map((invitation) => {
              const link = `${window.location.origin}/take/${invitation.token}`;
              return (
                <Paper key={invitation.id} variant="outlined" sx={{ p: 1.5 }}>
                  <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                    <Box sx={{ flexGrow: 1 }}>
                      <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{invitation.employeeName}</Typography>
                      <Typography variant="caption" color="text.secondary" sx={{ wordBreak: 'break-all' }}>{link}</Typography>
                    </Box>
                    <Chip size="small" label={invitation.status} />
                    <Tooltip title="Скопировать ссылку">
                      <IconButton size="small" onClick={() => void navigator.clipboard.writeText(link)}>
                        <ContentCopyIcon fontSize="small" />
                      </IconButton>
                    </Tooltip>
                  </Stack>
                </Paper>
              );
            })}
          </Stack>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Закрыть</Button>
      </DialogActions>
    </Dialog>
  );
}
