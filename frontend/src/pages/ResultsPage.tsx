import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  CircularProgress,
  Divider,
  LinearProgress,
  MenuItem,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import DownloadIcon from '@mui/icons-material/Download';
import DeleteSweepIcon from '@mui/icons-material/DeleteSweep';
import { api, CATEGORY_LABELS, formatDate, STATUS_LABELS } from '../lib/api';
import type { QuestionResult, ResultDetail, ResultSummary } from '../lib/api';

export const ResultsPage = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const [summaries, setSummaries] = useState<ResultSummary[]>([]);
  const [detail, setDetail] = useState<ResultDetail | null>(null);
  const [selectedId, setSelectedId] = useState(searchParams.get('survey') ?? '');
  const [loadingList, setLoadingList] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadDetail = useCallback(async (id: string) => {
    if (!id) return;
    setLoadingDetail(true);
    setError(null);
    try {
      setDetail(await api.result(id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось загрузить результаты');
    } finally {
      setLoadingDetail(false);
    }
  }, []);

  useEffect(() => {
    api
      .results()
      .then((list) => {
        setSummaries(list);
        if (!selectedId && list.length > 0) {
          setSelectedId(list[0].surveyId);
          setSearchParams({ survey: list[0].surveyId }, { replace: true });
        }
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'Не удалось загрузить список'))
      .finally(() => setLoadingList(false));
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (selectedId) void loadDetail(selectedId);
  }, [selectedId, loadDetail]);

  const exportReport = async (format: 'DOCX' | 'PDF') => {
    try {
      await api.exportReport(selectedId, format);
      setNotice(`Отчёт ${format} сформирован`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось сформировать отчёт');
    }
  };

  const exportAndDelete = async (format: 'DOCX' | 'PDF') => {
    if (!window.confirm('Сформировать отчёт и удалить данные опроса? Действие необратимо.')) return;
    try {
      await api.exportAndDelete(selectedId, format);
      setNotice(`Отчёт ${format} сформирован, данные опроса удалены`);
      setDetail(null);
      setSelectedId('');
      setSummaries(await api.results());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось выполнить экспорт с удалением');
    }
  };

  return (
    <>
      <Box sx={{ mb: 4 }}>
        <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Результаты опросов</Typography>
        <Typography variant="body2" color="text.secondary">
          Аналитика по опросам, выгрузка отчётов DOCX/PDF и удаление данных после экспорта
        </Typography>
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {notice && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setNotice(null)}>{notice}</Alert>}

      <Paper variant="outlined" sx={{ p: 2, mb: 3, borderRadius: 2 }}>
        <TextField
          select
          label="Опрос"
          value={selectedId}
          onChange={(event) => {
            setSelectedId(event.target.value);
            setSearchParams({ survey: event.target.value });
          }}
          sx={{ minWidth: 420 }}
          disabled={loadingList}
        >
          {summaries.map((summary) => (
            <MenuItem key={summary.surveyId} value={summary.surveyId}>
              {summary.title} ({summary.completed}/{summary.invited})
            </MenuItem>
          ))}
        </TextField>
      </Paper>

      {loadingDetail ? (
        <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>
      ) : detail ? (
        <>
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap', mb: 3 }}>
            <SummaryCard title="Приглашено" value={detail.invited} />
            <SummaryCard title="Завершили" value={detail.completed} />
            <SummaryCard title="Доля завершения" value={`${detail.completionRate}%`} />
            <SummaryCard title="Средняя оценка" value={detail.averageRating ?? '—'} />
          </Box>

          <Paper variant="outlined" sx={{ p: 2.5, mb: 3, borderRadius: 2 }}>
            <Stack direction="row" spacing={2} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
              <Box sx={{ flexGrow: 1 }}>
                <Typography variant="subtitle1" sx={{ fontWeight: 'bold' }}>{detail.title}</Typography>
                <Typography variant="caption" color="text.secondary">
                  {STATUS_LABELS[detail.status]} · {formatDate(detail.startDate)} — {formatDate(detail.endDate)}
                  {detail.anonymous ? ' · анонимный' : ''}
                  {detail.is360 ? ` · 360°${detail.targetEmployeeName ? ` (${detail.targetEmployeeName})` : ''}` : ''}
                </Typography>
              </Box>
              <Button startIcon={<DownloadIcon />} variant="outlined" onClick={() => void exportReport('DOCX')}>
                DOCX
              </Button>
              <Button startIcon={<DownloadIcon />} variant="outlined" onClick={() => void exportReport('PDF')}>
                PDF
              </Button>
              <Button
                startIcon={<DeleteSweepIcon />}
                color="error"
                variant="outlined"
                onClick={() => void exportAndDelete('DOCX')}
              >
                Экспорт и удаление
              </Button>
            </Stack>
          </Paper>

          <Stack spacing={2}>
            {detail.questions.map((question) => (
              <QuestionCard key={question.questionId} question={question} />
            ))}
          </Stack>

          {detail.is360 && detail.categories.length > 0 && (
            <Box sx={{ mt: 4 }}>
              <Typography variant="h6" sx={{ fontWeight: 'bold', mb: 2 }}>Разрез по категориям 360°</Typography>
              <Stack spacing={2}>
                {detail.categories.map((category) => (
                  <Paper key={category.category} variant="outlined" sx={{ p: 2.5, borderRadius: 2 }}>
                    <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
                      <Typography variant="subtitle1" sx={{ fontWeight: 'bold' }}>
                        {CATEGORY_LABELS[category.category]}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        приглашено {category.invited}, завершили {category.completed}, средняя {category.average ?? '—'}
                      </Typography>
                    </Stack>
                    <Divider sx={{ mb: 1 }} />
                    {category.questions.map((question) => (
                      <Box key={question.questionId} sx={{ mb: 1 }}>
                        <Typography variant="body2">{question.text}</Typography>
                        <Typography variant="caption" color="text.secondary">
                          ответов: {question.answersCount}{question.average != null ? `, средняя: ${question.average}` : ''}
                        </Typography>
                      </Box>
                    ))}
                  </Paper>
                ))}
              </Stack>
            </Box>
          )}
        </>
      ) : (
        !loadingList && (
          <Paper variant="outlined" sx={{ p: 6, textAlign: 'center', color: 'text.secondary' }}>
            Выберите опрос, чтобы увидеть результаты
          </Paper>
        )
      )}
    </>
  );
};

function SummaryCard({ title, value }: { title: string; value: number | string }) {
  return (
    <Card variant="outlined" sx={{ minWidth: 170, borderRadius: 2 }}>
      <CardContent>
        <Typography variant="caption" color="text.secondary">{title}</Typography>
        <Typography variant="h4" sx={{ fontWeight: 'bold' }}>{value}</Typography>
      </CardContent>
    </Card>
  );
}

function QuestionCard({ question }: { question: QuestionResult }) {
  const entries = Object.entries(question.distribution ?? {});
  const max = Math.max(1, ...entries.map(([, count]) => count));

  return (
    <Paper variant="outlined" sx={{ p: 2.5, borderRadius: 2 }}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}>
        <Typography variant="subtitle1" sx={{ fontWeight: 'bold' }}>{question.text}</Typography>
        <Typography variant="caption" color="text.secondary">ответов: {question.answersCount}</Typography>
      </Stack>

      {entries.length > 0 && (
        <Stack spacing={1} sx={{ mb: question.textAnswers.length > 0 ? 2 : 0 }}>
          {entries.map(([label, count]) => (
            <Box key={label}>
              <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
                <Typography variant="body2">{label}</Typography>
                <Typography variant="body2" color="text.secondary">{count}</Typography>
              </Stack>
              <LinearProgress
                variant="determinate"
                value={(count / max) * 100}
                sx={{ height: 8, borderRadius: 4 }}
              />
            </Box>
          ))}
        </Stack>
      )}

      {question.type === 'SCALE' && question.average != null && (
        <Alert severity="info" sx={{ mt: 1 }}>Средний балл: {question.average}</Alert>
      )}

      {question.textAnswers.length > 0 && (
        <Box>
          <Typography variant="subtitle2" sx={{ mb: 1 }}>Текстовые ответы</Typography>
          <Stack spacing={1}>
            {question.textAnswers.map((answer, index) => (
              <Paper key={index} variant="outlined" sx={{ p: 1.5, backgroundColor: '#FAFAFA' }}>
                <Typography variant="body2">{answer.value}</Typography>
                <Typography variant="caption" color="text.secondary">
                  {answer.respondentName ?? 'Анонимно'}
                </Typography>
              </Paper>
            ))}
          </Stack>
        </Box>
      )}
    </Paper>
  );
}
