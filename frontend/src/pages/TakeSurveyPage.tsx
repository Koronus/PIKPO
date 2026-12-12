import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Chip,
  CircularProgress,
  Divider,
  FormControlLabel,
  Paper,
  Radio,
  RadioGroup,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import { api, formatDate } from '../lib/api';
import type { PublicQuestion, PublicSurvey } from '../lib/api';

type AnswerState = Record<string, { value?: string; values?: string[] }>;

export const TakeSurveyPage = () => {
  const { token = '' } = useParams();
  const [survey, setSurvey] = useState<PublicSurvey | null>(null);
  const [answers, setAnswers] = useState<AnswerState>({});
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    api
      .publicSurvey(token)
      .then(setSurvey)
      .catch((err) => setError(err instanceof Error ? err.message : 'Ссылка недействительна или опрос уже завершён'))
      .finally(() => setLoading(false));
  }, [token]);

  const setValue = (questionId: string, value: string) =>
    setAnswers((prev) => ({ ...prev, [questionId]: { value } }));

  const toggleMulti = (questionId: string, option: string) =>
    setAnswers((prev) => {
      const current = prev[questionId]?.values ?? [];
      const next = current.includes(option)
        ? current.filter((item) => item !== option)
        : [...current, option];
      return { ...prev, [questionId]: { values: next } };
    });

  const submit = async () => {
    if (!survey) return;
    setError(null);
    for (const question of survey.questions) {
      if (!question.required) continue;
      const answer = answers[question.id];
      const empty =
        !answer ||
        ((answer.value == null || answer.value === '') && (!answer.values || answer.values.length === 0));
      if (empty) {
        setError(`Ответьте на обязательный вопрос: «${question.text}»`);
        return;
      }
    }
    setSubmitting(true);
    try {
      const payload = survey.questions
        .map((question) => {
          const answer = answers[question.id];
          if (!answer) return null;
          return {
            questionId: question.id,
            value: answer.value ?? null,
            values: answer.values ?? null,
          };
        })
        .filter((item): item is { questionId: string; value: string | null; values: string[] | null } => item !== null);
      const response = await api.submitPublicSurvey(token, payload);
      setSuccess(response.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось отправить ответы');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <Box sx={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        <CircularProgress />
      </Box>
    );
  }

  if (!survey) {
    return (
      <Box sx={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', p: 3 }}>
        <Paper sx={{ p: 4, maxWidth: 520 }}>
          <Typography variant="h5" sx={{ fontWeight: 'bold', mb: 2 }}>Опрос недоступен</Typography>
          <Alert severity="error">{error ?? 'Ссылка недействительна или срок прохождения истёк.'}</Alert>
        </Paper>
      </Box>
    );
  }

  if (success) {
    return (
      <Box sx={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', background: '#F8FAFC', p: 3 }}>
        <Paper sx={{ p: 5, maxWidth: 560, textAlign: 'center', borderRadius: 3 }}>
          <CheckCircleIcon color="success" sx={{ fontSize: 64, mb: 2 }} />
          <Typography variant="h5" sx={{ fontWeight: 'bold', mb: 1 }}>{success}</Typography>
          <Typography color="text.secondary">
            Спасибо! Ваши ответы по опросу «{survey.surveyTitle}» сохранены.
          </Typography>
        </Paper>
      </Box>
    );
  }

  return (
    <Box sx={{ minHeight: '100vh', background: '#F8FAFC', py: 5, px: 2 }}>
      <Box sx={{ maxWidth: 760, mx: 'auto' }}>
        <Box sx={{ mb: 3 }}>
          <Typography variant="h4" sx={{ fontWeight: 'bold' }}>{survey.surveyTitle}</Typography>
          {survey.description && (
            <Typography variant="body1" color="text.secondary" sx={{ mt: 1 }}>{survey.description}</Typography>
          )}
          <Stack direction="row" spacing={1} sx={{ mt: 2, flexWrap: 'wrap' }}>
            <Chip size="small" label={`Участник: ${survey.participantName}`} />
            <Chip size="small" label={`До ${formatDate(survey.endDate)}`} />
            {survey.anonymous && <Chip size="small" color="info" label="Анонимно" />}
          </Stack>
        </Box>

        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

        <Stack spacing={2}>
          {survey.questions.map((question, index) => (
            <QuestionBlock
              key={question.id}
              index={index}
              question={question}
              answer={answers[question.id]}
              onValue={(value) => setValue(question.id, value)}
              onToggle={(option) => toggleMulti(question.id, option)}
            />
          ))}
        </Stack>

        <Box sx={{ display: 'flex', justifyContent: 'flex-end', mt: 3 }}>
          <Button variant="contained" size="large" onClick={() => void submit()} disabled={submitting}>
            {submitting ? 'Отправляем…' : 'Отправить ответы'}
          </Button>
        </Box>
      </Box>
    </Box>
  );
};

function QuestionBlock({
  index,
  question,
  answer,
  onValue,
  onToggle,
}: {
  index: number;
  question: PublicQuestion;
  answer?: { value?: string; values?: string[] };
  onValue: (value: string) => void;
  onToggle: (option: string) => void;
}) {
  const options = question.type === 'YES_NO' ? ['Да', 'Нет'] : question.options ?? [];

  return (
    <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
      <Typography variant="subtitle1" sx={{ fontWeight: 'bold', mb: 2 }}>
        {index + 1}. {question.text}
        {question.required && <Typography component="span" color="error"> *</Typography>}
      </Typography>
      <Divider sx={{ mb: 2 }} />

      {(question.type === 'SINGLE_CHOICE' || question.type === 'YES_NO') && (
        <RadioGroup value={answer?.value ?? ''} onChange={(event) => onValue(event.target.value)}>
          {options.map((option) => (
            <FormControlLabel key={option} value={option} control={<Radio />} label={option} />
          ))}
        </RadioGroup>
      )}

      {question.type === 'MULTIPLE_CHOICE' && (
        <Stack>
          {options.map((option) => (
            <FormControlLabel
              key={option}
              control={
                <Checkbox
                  checked={(answer?.values ?? []).includes(option)}
                  onChange={() => onToggle(option)}
                />
              }
              label={option}
            />
          ))}
        </Stack>
      )}

      {question.type === 'TEXT' && (
        <TextField
          fullWidth
          multiline
          minRows={3}
          value={answer?.value ?? ''}
          onChange={(event) => onValue(event.target.value)}
          placeholder="Введите ответ"
        />
      )}

      {question.type === 'SCALE' && (
        <Stack spacing={1}>
          <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }}>
            {Array.from({ length: 10 }, (_, i) => i + 1).map((score) => (
              <Button
                key={score}
                variant={answer?.value === String(score) ? 'contained' : 'outlined'}
                onClick={() => onValue(String(score))}
                sx={{ minWidth: 44 }}
              >
                {score}
              </Button>
            ))}
          </Stack>
          <Typography variant="caption" color="text.secondary">1 — минимальная оценка, 10 — максимальная</Typography>
        </Stack>
      )}
    </Paper>
  );
}
