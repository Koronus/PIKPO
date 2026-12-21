import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Divider,
  FormControl,
  FormControlLabel,
  IconButton,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Snackbar,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import { api, QUESTION_TYPE_LABELS } from '../lib/api';
import type { ParticipantOption, QuestionInput, QuestionType, Template } from '../lib/api';

interface OptionItem {
  id: string;
  text: string;
}

interface QuestionItem {
  id: string;
  text: string;
  type: QuestionType;
  options: OptionItem[];
  required: boolean;
}

const TYPES: QuestionType[] = ['SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'TEXT', 'SCALE', 'YES_NO'];

const toLocalInput = (date: Date) => {
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
};

const emptyQuestion = (type: QuestionType = 'SINGLE_CHOICE'): QuestionItem => ({
  id: `q-${Date.now()}-${Math.random().toString(16).slice(2)}`,
  text: '',
  type,
  options: type === 'YES_NO' ? [] : [
    { id: `o-${Date.now()}-1`, text: '' },
    { id: `o-${Date.now()}-2`, text: '' },
  ],
  required: true,
});

export const CreateSurveyPage = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const initialTemplateId = searchParams.get('template');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [startDate, setStartDate] = useState(() => toLocalInput(new Date()));
  const [endDate, setEndDate] = useState(() => toLocalInput(new Date(Date.now() + 14 * 24 * 3600 * 1000)));
  const [anonymous, setAnonymous] = useState(false);
  const [is360, setIs360] = useState(false);
  const [targetEmployeeId, setTargetEmployeeId] = useState('');
  const [autoDeleteDays, setAutoDeleteDays] = useState('365');
  const [deleteAfterExport, setDeleteAfterExport] = useState(false);
  const [questions, setQuestions] = useState<QuestionItem[]>([emptyQuestion()]);
  const [templates, setTemplates] = useState<Template[]>([]);
  const [employees, setEmployees] = useState<ParticipantOption[]>([]);
  const [templateId, setTemplateId] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    Promise.all([api.templates(), api.participants()])
      .then(([templateList, employeeList]) => {
        const activeTemplates = templateList.filter((template) => template.status === 'ACTIVE');
        setTemplates(activeTemplates);
        setEmployees(employeeList);
        const preselected = initialTemplateId
          ? activeTemplates.find((template) => template.id === initialTemplateId)
          : undefined;
        if (preselected) {
          setTemplateId(preselected.id);
          setTitle(preselected.title);
          if (preselected.description) setDescription(preselected.description);
          setQuestions(
            preselected.questions.map((question, index) => ({
              id: `q-t-${index}-${Date.now()}`,
              text: question.text,
              type: question.type,
              options: (question.options ?? []).map((option, optionIndex) => ({
                id: `o-t-${index}-${optionIndex}`,
                text: option,
              })),
              required: question.required,
            })),
          );
        }
      })
      .catch(() => undefined);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const selectedTemplate = useMemo(
    () => templates.find((template) => template.id === templateId),
    [templates, templateId],
  );

  const applyTemplate = (id: string) => {
    setTemplateId(id);
    const template = templates.find((item) => item.id === id);
    if (!template) return;
    if (!title) setTitle(template.title);
    if (!description && template.description) setDescription(template.description);
    setQuestions(
      template.questions.map((question, index) => ({
        id: `q-t-${index}-${Date.now()}`,
        text: question.text,
        type: question.type,
        options: (question.options ?? []).map((option, optionIndex) => ({
          id: `o-t-${index}-${optionIndex}`,
          text: option,
        })),
        required: question.required,
      })),
    );
  };

  const updateQuestion = (id: string, patch: Partial<QuestionItem>) => {
    setQuestions((prev) => prev.map((question) => (question.id === id ? { ...question, ...patch } : question)));
  };

  const changeType = (id: string, type: QuestionType) => {
    setQuestions((prev) =>
      prev.map((question) => {
        if (question.id !== id) return question;
        const options = type === 'YES_NO'
          ? []
          : question.options.length > 0
            ? question.options
            : [
                { id: `o-${Date.now()}-1`, text: '' },
                { id: `o-${Date.now()}-2`, text: '' },
              ];
        return { ...question, type, options };
      }),
    );
  };

  const submit = async () => {
    setError(null);
    if (title.trim().length < 3) {
      setError('Тема должна содержать минимум 3 символа');
      return;
    }
    const start = new Date(startDate);
    const end = new Date(endDate);
    if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())) {
      setError('Укажите корректные даты начала и окончания');
      return;
    }
    if (end <= start) {
      setError('Дата окончания должна быть позже даты начала');
      return;
    }
    if (is360 && !targetEmployeeId) {
      setError('Для опроса 360° выберите оцениваемого сотрудника');
      return;
    }
    const preparedQuestions: QuestionInput[] = questions
      .filter((question) => question.text.trim())
      .map((question) => ({
        text: question.text.trim(),
        type: question.type,
        options:
          question.type === 'YES_NO'
            ? ['Да', 'Нет']
            : question.type === 'TEXT' || question.type === 'SCALE'
              ? null
              : question.options.map((option) => option.text.trim()).filter(Boolean),
        required: question.required,
      }));
    if (preparedQuestions.length === 0) {
      setError('Добавьте хотя бы один вопрос');
      return;
    }

    setSaving(true);
    try {
      await api.createSurvey({
        title: title.trim(),
        description: description.trim() || null,
        startDate: start.toISOString(),
        endDate: end.toISOString(),
        templateId: templateId || null,
        questions: preparedQuestions,
        autoDeleteDays: autoDeleteDays ? Number(autoDeleteDays) : null,
        deleteAfterExport,
        anonymous,
        is360,
        targetEmployeeId: is360 ? targetEmployeeId : null,
        status: 'DRAFT',
      });
      setNotice('Опрос создан. Выберите участников и запустите его.');
      setTimeout(() => navigate('/surveys'), 900);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось создать опрос');
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', mb: 4 }}>
        <Box>
          <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Создание опроса</Typography>
          <Typography variant="body2" color="text.secondary">Настройка параметров и вопросов опроса</Typography>
        </Box>
        <Button variant="outlined" onClick={() => navigate('/surveys')}>К списку опросов</Button>
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      <Paper variant="outlined" sx={{ p: 3, mb: 3, borderRadius: 2 }}>
        <Typography variant="h6" sx={{ fontWeight: 'bold', mb: 2 }}>Основные параметры</Typography>
        <Stack spacing={2}>
          <TextField
            label="Название опроса"
            fullWidth
            value={title}
            onChange={(event) => setTitle(event.target.value)}
            placeholder="Например, Оценка адаптации новых сотрудников"
          />
          <TextField
            label="Описание"
            fullWidth
            multiline
            minRows={2}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
          />
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField
              label="Дата начала"
              type="datetime-local"
              value={startDate}
              onChange={(event) => setStartDate(event.target.value)}
              slotProps={{ inputLabel: { shrink: true } }}
              sx={{ minWidth: 240 }}
            />
            <TextField
              label="Дата окончания"
              type="datetime-local"
              value={endDate}
              onChange={(event) => setEndDate(event.target.value)}
              slotProps={{ inputLabel: { shrink: true } }}
              sx={{ minWidth: 240 }}
            />
            <TextField
              label="Хранить результаты, дней"
              type="number"
              value={autoDeleteDays}
              onChange={(event) => setAutoDeleteDays(event.target.value)}
              sx={{ width: 200 }}
            />
          </Box>
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <FormControl sx={{ minWidth: 280 }}>
              <InputLabel>Шаблон (необязательно)</InputLabel>
              <Select label="Шаблон (необязательно)" value={templateId} onChange={(event) => applyTemplate(event.target.value)}>
                <MenuItem value="">Без шаблона</MenuItem>
                {templates.map((template) => (
                  <MenuItem key={template.id} value={template.id}>{template.title}</MenuItem>
                ))}
              </Select>
            </FormControl>
            {is360 && (
              <FormControl sx={{ minWidth: 280 }}>
                <InputLabel>Оцениваемый сотрудник</InputLabel>
                <Select label="Оцениваемый сотрудник" value={targetEmployeeId} onChange={(event) => setTargetEmployeeId(event.target.value)}>
                  {employees.map((employee) => (
                    <MenuItem key={employee.id} value={employee.id}>{employee.fullName}{employee.department ? ` · ${employee.department}` : ''}</MenuItem>
                  ))}
                </Select>
              </FormControl>
            )}
          </Box>
          <Stack direction="row" spacing={3} sx={{ flexWrap: 'wrap' }}>
            <FormControlLabel
              control={<Checkbox checked={anonymous} onChange={(event) => setAnonymous(event.target.checked)} />}
              label="Анонимный опрос"
            />
            <FormControlLabel
              control={<Checkbox checked={is360} onChange={(event) => setIs360(event.target.checked)} />}
              label="Оценка 360°"
            />
            <FormControlLabel
              control={<Checkbox checked={deleteAfterExport} onChange={(event) => setDeleteAfterExport(event.target.checked)} />}
              label="Удалить данные после экспорта отчёта"
            />
          </Stack>
          {selectedTemplate && (
            <Alert severity="info">
              Вопросы заполнены из шаблона «{selectedTemplate.title}» — их можно отредактировать.
            </Alert>
          )}
        </Stack>
      </Paper>

      <Paper variant="outlined" sx={{ p: 3, mb: 3, borderRadius: 2 }}>
        <Typography variant="h6" sx={{ fontWeight: 'bold' }}>Вопросы</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
          Поддерживаются пять типов вопросов: один вариант, несколько вариантов, текст, шкала и да/нет.
        </Typography>

        <Stack spacing={3}>
          {questions.map((question, index) => (
            <Paper key={question.id} variant="outlined" sx={{ p: 2.5, borderRadius: 2, backgroundColor: '#FAFAFA' }}>
              <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
                <Typography variant="subtitle2" sx={{ fontWeight: 'bold' }}>Вопрос {index + 1}</Typography>
                {questions.length > 1 && (
                  <IconButton size="small" color="error" onClick={() => setQuestions((prev) => prev.filter((item) => item.id !== question.id))}>
                    <DeleteIcon fontSize="small" />
                  </IconButton>
                )}
              </Box>

              <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
                <TextField
                  label="Текст вопроса"
                  value={question.text}
                  onChange={(event) => updateQuestion(question.id, { text: event.target.value })}
                  sx={{ flex: 2, minWidth: 260 }}
                />
                <FormControl sx={{ flex: 1, minWidth: 220 }}>
                  <InputLabel>Тип ответа</InputLabel>
                  <Select label="Тип ответа" value={question.type} onChange={(event) => changeType(question.id, event.target.value as QuestionType)}>
                    {TYPES.map((type) => (
                      <MenuItem key={type} value={type}>{QUESTION_TYPE_LABELS[type]}</MenuItem>
                    ))}
                  </Select>
                </FormControl>
              </Box>

              <FormControlLabel
                sx={{ mt: 1 }}
                control={
                  <Checkbox
                    size="small"
                    checked={question.required}
                    onChange={(event) => updateQuestion(question.id, { required: event.target.checked })}
                  />
                }
                label="Обязательный вопрос"
              />

              {(question.type === 'SINGLE_CHOICE' || question.type === 'MULTIPLE_CHOICE') && (
                <Box sx={{ mt: 1, pl: 2, borderLeft: '2px solid #E0E0E0' }}>
                  <Stack spacing={1}>
                    {question.options.map((option, optionIndex) => (
                      <Box key={option.id} sx={{ display: 'flex', gap: 1 }}>
                        <TextField
                          size="small"
                          fullWidth
                          placeholder={`Вариант ${optionIndex + 1}`}
                          value={option.text}
                          onChange={(event) =>
                            updateQuestion(question.id, {
                              options: question.options.map((item) =>
                                item.id === option.id ? { ...item, text: event.target.value } : item,
                              ),
                            })
                          }
                        />
                        {question.options.length > 1 && (
                          <IconButton
                            size="small"
                            onClick={() =>
                              updateQuestion(question.id, {
                                options: question.options.filter((item) => item.id !== option.id),
                              })
                            }
                          >
                            <DeleteIcon fontSize="small" />
                          </IconButton>
                        )}
                      </Box>
                    ))}
                    <Box>
                      <Button
                        size="small"
                        startIcon={<AddIcon />}
                        onClick={() =>
                          updateQuestion(question.id, {
                            options: [...question.options, { id: `o-${Date.now()}`, text: '' }],
                          })
                        }
                      >
                        Добавить вариант
                      </Button>
                    </Box>
                  </Stack>
                </Box>
              )}
            </Paper>
          ))}
        </Stack>

        <Button sx={{ mt: 2 }} startIcon={<AddIcon />} onClick={() => setQuestions((prev) => [...prev, emptyQuestion()])}>
          Добавить вопрос
        </Button>
      </Paper>

      <Divider sx={{ my: 3 }} />
      <Box sx={{ display: 'flex', justifyContent: 'flex-end', gap: 2 }}>
        <Button variant="outlined" onClick={() => navigate('/surveys')}>Отмена</Button>
        <Button variant="contained" onClick={() => void submit()} disabled={saving}>
          {saving ? 'Сохраняем…' : 'Создать опрос'}
        </Button>
      </Box>

      <Snackbar open={Boolean(notice)} autoHideDuration={3000} message={notice} onClose={() => setNotice(null)} />
    </>
  );
};
