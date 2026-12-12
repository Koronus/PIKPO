import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  IconButton,
  InputLabel,
  MenuItem,
  Paper,
  Select,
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
import EditIcon from '@mui/icons-material/Edit';
import ArchiveIcon from '@mui/icons-material/Archive';
import PlayArrowIcon from '@mui/icons-material/PlayArrow';
import DeleteIcon from '@mui/icons-material/Delete';
import { api, formatDate, QUESTION_TYPE_LABELS } from '../lib/api';
import type { QuestionInput, QuestionType, Template } from '../lib/api';
import { useAuth } from '../lib/auth';

interface EditableQuestion {
  key: string;
  text: string;
  type: QuestionType;
  optionsText: string;
  required: boolean;
}

const TYPES: QuestionType[] = ['SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'TEXT', 'SCALE', 'YES_NO'];

const newQuestion = (): EditableQuestion => ({
  key: `q-${Date.now()}-${Math.random().toString(16).slice(2)}`,
  text: '',
  type: 'SINGLE_CHOICE',
  optionsText: '',
  required: true,
});

export const TemplatesPage = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [templates, setTemplates] = useState<Template[]>([]);
  const [includeArchived, setIncludeArchived] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [editing, setEditing] = useState<Template | 'new' | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setTemplates(await api.templates(includeArchived));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось загрузить шаблоны');
    } finally {
      setLoading(false);
    }
  }, [includeArchived]);

  useEffect(() => {
    void load();
  }, [load]);

  const archive = async (template: Template) => {
    if (!window.confirm(`Отправить шаблон «${template.title}» в архив?`)) return;
    try {
      await api.archiveTemplate(template.id);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось архивировать шаблон');
    }
  };

  const isHr = user?.role === 'HR';

  return (
    <>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', mb: 4 }}>
        <Box>
          <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Шаблоны опросов</Typography>
          <Typography variant="body2" color="text.secondary">Библиотека заготовок для быстрого запуска</Typography>
        </Box>
        {isHr && (
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setEditing('new')}>
            Создать шаблон
          </Button>
        )}
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      <Box sx={{ mb: 2 }}>
        <Button variant={includeArchived ? 'contained' : 'outlined'} size="small" onClick={() => setIncludeArchived((prev) => !prev)}>
          {includeArchived ? 'Показать только активные' : 'Показать архив'}
        </Button>
      </Box>

      <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
        <Table>
          <TableHead>
            <TableRow>
              <TableCell>Название</TableCell>
              <TableCell>Автор</TableCell>
              <TableCell align="right">Вопросов</TableCell>
              <TableCell>Обновлён</TableCell>
              <TableCell>Статус</TableCell>
              <TableCell align="right">Действия</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={6} align="center" sx={{ py: 6 }}><CircularProgress size={28} /></TableCell>
              </TableRow>
            ) : templates.length === 0 ? (
              <TableRow>
                <TableCell colSpan={6} align="center" sx={{ py: 6, color: 'text.secondary' }}>
                  Шаблонов пока нет
                </TableCell>
              </TableRow>
            ) : (
              templates.map((template) => (
                <TableRow key={template.id} hover>
                  <TableCell>
                    <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{template.title}</Typography>
                    <Typography variant="caption" color="text.secondary">{template.description}</Typography>
                  </TableCell>
                  <TableCell>{template.authorName}</TableCell>
                  <TableCell align="right">{template.questionsCount}</TableCell>
                  <TableCell>{formatDate(template.updatedAt)}</TableCell>
                  <TableCell>
                    <Chip
                      size="small"
                      label={template.status === 'ACTIVE' ? 'Активен' : 'Архив'}
                      color={template.status === 'ACTIVE' ? 'success' : 'default'}
                    />
                  </TableCell>
                  <TableCell align="right">
                    <Stack direction="row" spacing={0.5} sx={{ justifyContent: 'flex-end' }}>
                      <Tooltip title="Создать опрос по шаблону">
                        <IconButton size="small" onClick={() => navigate(`/surveys/new?template=${template.id}`)}>
                          <PlayArrowIcon fontSize="small" />
                        </IconButton>
                      </Tooltip>
                      {isHr && template.status === 'ACTIVE' && (
                        <>
                          <Tooltip title="Редактировать">
                            <IconButton size="small" onClick={() => setEditing(template)}>
                              <EditIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                          <Tooltip title="В архив">
                            <IconButton size="small" onClick={() => void archive(template)}>
                              <ArchiveIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        </>
                      )}
                    </Stack>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </TableContainer>

      {editing && (
        <TemplateDialog
          template={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={async () => {
            setEditing(null);
            await load();
          }}
        />
      )}
    </>
  );
};

function TemplateDialog({
  template,
  onClose,
  onSaved,
}: {
  template: Template | null;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [title, setTitle] = useState(template?.title ?? '');
  const [description, setDescription] = useState(template?.description ?? '');
  const [questions, setQuestions] = useState<EditableQuestion[]>(
    template
      ? template.questions.map((question) => ({
          key: question.id,
          text: question.text,
          type: question.type,
          optionsText: (question.options ?? []).join('\n'),
          required: question.required,
        }))
      : [newQuestion()],
  );
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const update = (key: string, patch: Partial<EditableQuestion>) =>
    setQuestions((prev) => prev.map((question) => (question.key === key ? { ...question, ...patch } : question)));

  const save = async () => {
    if (title.trim().length < 3) {
      setError('Название должно содержать минимум 3 символа');
      return;
    }
    const prepared: QuestionInput[] = questions
      .filter((question) => question.text.trim())
      .map((question) => ({
        text: question.text.trim(),
        type: question.type,
        options:
          question.type === 'YES_NO'
            ? ['Да', 'Нет']
            : question.type === 'TEXT' || question.type === 'SCALE'
              ? null
              : question.optionsText.split('\n').map((line) => line.trim()).filter(Boolean),
        required: question.required,
      }));
    if (prepared.length === 0) {
      setError('Добавьте хотя бы один вопрос');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const body = { title: title.trim(), description: description.trim() || null, questions: prepared };
      if (template) await api.updateTemplate(template.id, body);
      else await api.createTemplate(body);
      onSaved();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось сохранить шаблон');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>{template ? 'Редактирование шаблона' : 'Новый шаблон'}</DialogTitle>
      <DialogContent dividers>
        <Stack spacing={2}>
          {error && <Alert severity="error">{error}</Alert>}
          <TextField label="Название" value={title} onChange={(event) => setTitle(event.target.value)} fullWidth />
          <TextField
            label="Описание"
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            fullWidth
            multiline
            minRows={2}
          />
          <Typography variant="subtitle2" sx={{ fontWeight: 'bold' }}>Вопросы</Typography>
          {questions.map((question, index) => (
            <Paper key={question.key} variant="outlined" sx={{ p: 2 }}>
              <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
                <TextField
                  label={`Вопрос ${index + 1}`}
                  value={question.text}
                  onChange={(event) => update(question.key, { text: event.target.value })}
                  fullWidth
                />
                <FormControl sx={{ minWidth: 190 }}>
                  <InputLabel>Тип</InputLabel>
                  <Select label="Тип" value={question.type} onChange={(event) => update(question.key, { type: event.target.value as QuestionType })}>
                    {TYPES.map((type) => (
                      <MenuItem key={type} value={type}>{QUESTION_TYPE_LABELS[type]}</MenuItem>
                    ))}
                  </Select>
                </FormControl>
                <IconButton
                  color="error"
                  disabled={questions.length === 1}
                  onClick={() => setQuestions((prev) => prev.filter((item) => item.key !== question.key))}
                >
                  <DeleteIcon />
                </IconButton>
              </Stack>
              {(question.type === 'SINGLE_CHOICE' || question.type === 'MULTIPLE_CHOICE') && (
                <TextField
                  sx={{ mt: 1 }}
                  label="Варианты (по одному в строке)"
                  value={question.optionsText}
                  onChange={(event) => update(question.key, { optionsText: event.target.value })}
                  fullWidth
                  multiline
                  minRows={2}
                />
              )}
            </Paper>
          ))}
          <Box>
            <Button startIcon={<AddIcon />} onClick={() => setQuestions((prev) => [...prev, newQuestion()])}>
              Добавить вопрос
            </Button>
          </Box>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Отмена</Button>
        <Button variant="contained" onClick={() => void save()} disabled={saving}>
          {saving ? 'Сохраняем…' : 'Сохранить'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
