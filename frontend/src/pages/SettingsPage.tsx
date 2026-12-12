import { useEffect, useState } from 'react';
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
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Snackbar,
  Stack,
  Tab,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import SaveIcon from '@mui/icons-material/Save';
import AddIcon from '@mui/icons-material/Add';
import { api, EVENT_TYPE_LABELS, formatDateTime, TARGET_ROLE_LABELS } from '../lib/api';
import type {
  AuditLog,
  EventType,
  MailLog,
  Rule,
  Settings,
  TargetRole,
  Template,
} from '../lib/api';

export const SettingsPage = () => {
  const [tab, setTab] = useState(0);
  const [settings, setSettings] = useState<Settings | null>(null);
  const [rules, setRules] = useState<Rule[]>([]);
  const [templates, setTemplates] = useState<Template[]>([]);
  const [mailLogs, setMailLogs] = useState<MailLog[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLog[]>([]);
  const [retentionDays, setRetentionDays] = useState('365');
  const [reminderDays, setReminderDays] = useState('3');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [ruleDialog, setRuleDialog] = useState(false);

  const loadAll = async () => {
    setLoading(true);
    setError(null);
    try {
      const [settingsData, rulesData, templatesData, mailData, auditData] = await Promise.all([
        api.settings(),
        api.rules(),
        api.templates(),
        api.mailLogs(),
        api.auditLogs(),
      ]);
      setSettings(settingsData);
      setRetentionDays(String(settingsData.retentionDays));
      setReminderDays(String(settingsData.reminderDays));
      setRules(rulesData);
      setTemplates(templatesData.filter((template) => template.status === 'ACTIVE'));
      setMailLogs(mailData);
      setAuditLogs(auditData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось загрузить настройки');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadAll();
  }, []);

  const saveSettings = async () => {
    setError(null);
    try {
      const updated = await api.updateSettings({
        retentionDays: Number(retentionDays),
        reminderDays: Number(reminderDays),
      });
      setSettings(updated);
      setNotice('Настройки сохранены (действуют до перезапуска)');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось сохранить настройки');
    }
  };

  const runJob = async (name: string) => {
    try {
      const response = await api.runJob(name);
      setNotice(`Задача «${name}»: ${response.message ?? response.status}`);
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось запустить задачу');
    }
  };

  const disableRule = async (rule: Rule) => {
    try {
      await api.disableRule(rule.id);
      setNotice(`Правило «${rule.name}» отключено`);
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось отключить правило');
    }
  };

  return (
    <>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Настройки системы</Typography>
        <Typography variant="body2" color="text.secondary">
          Политики хранения, автоматизация, журналы почты и аудита
        </Typography>
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      <Tabs value={tab} onChange={(_, value) => setTab(value)} sx={{ mb: 3 }}>
        <Tab label="Параметры" />
        <Tab label="Правила автоматизации" />
        <Tab label="Журнал писем" />
        <Tab label="Аудит" />
      </Tabs>

      {loading ? (
        <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>
      ) : (
        <>
          {tab === 0 && settings && (
            <Stack spacing={3}>
              <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
                <Typography variant="h6" sx={{ fontWeight: 'bold', mb: 2 }}>Хранение и напоминания</Typography>
                <Stack direction="row" spacing={2} sx={{ flexWrap: 'wrap' }}>
                  <TextField
                    label="Хранить результаты, дней"
                    type="number"
                    value={retentionDays}
                    onChange={(event) => setRetentionDays(event.target.value)}
                    sx={{ width: 240 }}
                  />
                  <TextField
                    label="Напомнить за N дней до окончания"
                    type="number"
                    value={reminderDays}
                    onChange={(event) => setReminderDays(event.target.value)}
                    sx={{ width: 280 }}
                  />
                  <Button variant="contained" startIcon={<SaveIcon />} onClick={() => void saveSettings()}>
                    Сохранить
                  </Button>
                </Stack>
              </Paper>

              <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
                <Typography variant="h6" sx={{ fontWeight: 'bold', mb: 2 }}>Интеграции и окружение</Typography>
                <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }}>
                  <Chip label={`Публичный адрес: ${settings.publicBaseUrl}`} />
                  <Chip label={settings.mailEnabled ? 'SMTP включён' : 'SMTP выключен (лог-режим)'} color={settings.mailEnabled ? 'success' : 'default'} />
                  <Chip label={settings.webhookConfigured ? 'Webhook настроен' : 'Webhook без токена'} color={settings.webhookConfigured ? 'success' : 'warning'} />
                  <Chip label={settings.seedEnabled ? 'Демо-данные включены' : 'Демо-данные выключены'} />
                </Stack>
              </Paper>

              <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
                <Typography variant="h6" sx={{ fontWeight: 'bold', mb: 1 }}>Ручной запуск планировщика</Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                  Используется для демонстрации задач: напоминания, истечение сроков, удаление по retention и автоопросы.
                </Typography>
                <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }}>
                  <Button variant="outlined" onClick={() => void runJob('reminder')}>Напоминания</Button>
                  <Button variant="outlined" onClick={() => void runJob('expiry')}>Истечение сроков</Button>
                  <Button variant="outlined" onClick={() => void runJob('retention')}>Очистка по retention</Button>
                  <Button variant="outlined" onClick={() => void runJob('auto-survey')}>Автоопросы</Button>
                </Stack>
              </Paper>
            </Stack>
          )}

          {tab === 1 && (
            <>
              <Box sx={{ display: 'flex', justifyContent: 'flex-end', mb: 2 }}>
                <Button variant="contained" startIcon={<AddIcon />} onClick={() => setRuleDialog(true)}>
                  Создать правило
                </Button>
              </Box>
              <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
                <Table>
                  <TableHead>
                    <TableRow>
                      <TableCell>Правило</TableCell>
                      <TableCell>Событие</TableCell>
                      <TableCell>Шаблон</TableCell>
                      <TableCell>Кому</TableCell>
                      <TableCell align="right">Смещение, дней</TableCell>
                      <TableCell>Статус</TableCell>
                      <TableCell align="right">Действие</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {rules.length === 0 ? (
                      <TableRow>
                        <TableCell colSpan={7} align="center" sx={{ py: 5, color: 'text.secondary' }}>
                          Правил пока нет
                        </TableCell>
                      </TableRow>
                    ) : (
                      rules.map((rule) => (
                        <TableRow key={rule.id} hover>
                          <TableCell>
                            <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{rule.name}</Typography>
                            <Typography variant="caption" color="text.secondary">автор {rule.authorName}</Typography>
                          </TableCell>
                          <TableCell>{EVENT_TYPE_LABELS[rule.eventType]}</TableCell>
                          <TableCell>{rule.templateTitle}</TableCell>
                          <TableCell>{TARGET_ROLE_LABELS[rule.targetRole]}</TableCell>
                          <TableCell align="right">{rule.offsetDays ?? '—'}</TableCell>
                          <TableCell>
                            <Chip size="small" label={rule.active ? 'Активно' : 'Отключено'} color={rule.active ? 'success' : 'default'} />
                          </TableCell>
                          <TableCell align="right">
                            {rule.active && (
                              <Button size="small" onClick={() => void disableRule(rule)}>Отключить</Button>
                            )}
                          </TableCell>
                        </TableRow>
                      ))
                    )}
                  </TableBody>
                </Table>
              </TableContainer>
            </>
          )}

          {tab === 2 && (
            <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
              <Table>
                <TableHead>
                  <TableRow>
                    <TableCell>Получатель</TableCell>
                    <TableCell>Тип</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell>Ошибка</TableCell>
                    <TableCell>Время</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {mailLogs.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={5} align="center" sx={{ py: 5, color: 'text.secondary' }}>
                        Письма ещё не отправлялись
                      </TableCell>
                    </TableRow>
                  ) : (
                    mailLogs.map((log) => (
                      <TableRow key={log.id} hover>
                        <TableCell>{log.recipientEmail}</TableCell>
                        <TableCell>{log.type}</TableCell>
                        <TableCell>
                          <Chip
                            size="small"
                            label={log.status}
                            color={log.status === 'SENT' ? 'success' : log.status === 'FAILED' ? 'error' : 'default'}
                          />
                        </TableCell>
                        <TableCell>{log.error ?? '—'}</TableCell>
                        <TableCell>{formatDateTime(log.createdAt)}</TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}

          {tab === 3 && (
            <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
              <Table>
                <TableHead>
                  <TableRow>
                    <TableCell>Действие</TableCell>
                    <TableCell>Объект</TableCell>
                    <TableCell>Роль</TableCell>
                    <TableCell>Детали</TableCell>
                    <TableCell>Время</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {auditLogs.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={5} align="center" sx={{ py: 5, color: 'text.secondary' }}>
                        Записей аудита нет
                      </TableCell>
                    </TableRow>
                  ) : (
                    auditLogs.map((log) => (
                      <TableRow key={log.id} hover>
                        <TableCell>{log.action}</TableCell>
                        <TableCell>{log.entityType ?? '—'} {log.entityId ? `#${log.entityId.slice(0, 8)}` : ''}</TableCell>
                        <TableCell>{log.actorRole ?? '—'}</TableCell>
                        <TableCell>{log.details ?? '—'}</TableCell>
                        <TableCell>{formatDateTime(log.createdAt)}</TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </>
      )}

      {ruleDialog && (
        <RuleDialog
          templates={templates}
          onClose={() => setRuleDialog(false)}
          onSaved={async () => {
            setRuleDialog(false);
            setNotice('Правило создано');
            await loadAll();
          }}
        />
      )}

      <Snackbar open={Boolean(notice)} autoHideDuration={4000} message={notice} onClose={() => setNotice(null)} />
    </>
  );
};

function RuleDialog({
  templates,
  onClose,
  onSaved,
}: {
  templates: Template[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const [name, setName] = useState('');
  const [eventType, setEventType] = useState<EventType>('NEWBIE_2_DAYS');
  const [templateId, setTemplateId] = useState(templates[0]?.id ?? '');
  const [targetRole, setTargetRole] = useState<TargetRole>('SELF');
  const [offsetDays, setOffsetDays] = useState('2');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const save = async () => {
    if (!name.trim()) {
      setError('Укажите название правила');
      return;
    }
    if (!templateId) {
      setError('Выберите шаблон');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      await api.createRule({
        name: name.trim(),
        eventType,
        templateId,
        targetRole,
        offsetDays: offsetDays === '' ? null : Number(offsetDays),
        active: true,
      });
      onSaved();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось создать правило');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Новое правило автоматизации</DialogTitle>
      <DialogContent dividers>
        <Stack spacing={2}>
          {error && <Alert severity="error">{error}</Alert>}
          <TextField label="Название правила" value={name} onChange={(event) => setName(event.target.value)} fullWidth />
          <FormControl fullWidth>
            <InputLabel>Событие</InputLabel>
            <Select label="Событие" value={eventType} onChange={(event) => setEventType(event.target.value as EventType)}>
              {(Object.keys(EVENT_TYPE_LABELS) as EventType[]).map((type) => (
                <MenuItem key={type} value={type}>{EVENT_TYPE_LABELS[type]}</MenuItem>
              ))}
            </Select>
          </FormControl>
          <FormControl fullWidth>
            <InputLabel>Шаблон</InputLabel>
            <Select label="Шаблон" value={templateId} onChange={(event) => setTemplateId(event.target.value)}>
              {templates.map((template) => (
                <MenuItem key={template.id} value={template.id}>{template.title}</MenuItem>
              ))}
            </Select>
          </FormControl>
          <FormControl fullWidth>
            <InputLabel>Кому назначить</InputLabel>
            <Select label="Кому назначить" value={targetRole} onChange={(event) => setTargetRole(event.target.value as TargetRole)}>
              {(Object.keys(TARGET_ROLE_LABELS) as TargetRole[]).map((role) => (
                <MenuItem key={role} value={role}>{TARGET_ROLE_LABELS[role]}</MenuItem>
              ))}
            </Select>
          </FormControl>
          <TextField
            label="Смещение, дней"
            type="number"
            value={offsetDays}
            onChange={(event) => setOffsetDays(event.target.value)}
            fullWidth
          />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Отмена</Button>
        <Button variant="contained" onClick={() => void save()} disabled={saving}>
          {saving ? 'Сохраняем…' : 'Создать'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
