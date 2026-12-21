const API_BASE = import.meta.env.VITE_API_URL ?? '/api';
const TOKEN_KEY = 'directum.token';

export type Role = 'HR' | 'MANAGER' | 'EMPLOYEE';

// API role codes are stored in existing accounts and tokens.
export const ROLE_LABELS: Record<Role, string> = {
  HR: 'Администратор сайта',
  MANAGER: 'Автор опроса',
  EMPLOYEE: 'Сотрудник',
};
export type SurveyStatus = 'DRAFT' | 'READY' | 'ACTIVE' | 'COMPLETED' | 'EXPIRED';
export type QuestionType = 'SINGLE_CHOICE' | 'MULTIPLE_CHOICE' | 'TEXT' | 'SCALE' | 'YES_NO';
export type InvitationStatus = 'INVITED' | 'SENT' | 'REMINDED' | 'COMPLETED' | 'EXPIRED';
export type EvaluatorCategory = 'SELF' | 'MANAGER' | 'PEER' | 'SUBORDINATE';
export type TemplateStatus = 'ACTIVE' | 'ARCHIVED';
export type EventType =
  | 'NEWBIE_2_DAYS'
  | 'NEWBIE_1_MONTH'
  | 'NEWBIE_3_MONTHS'
  | 'NEWBIE_6_MONTHS'
  | 'NEWBIE_1_YEAR'
  | 'CERTIFICATION_PASSED'
  | 'MENTOR_FEEDBACK'
  | 'TRANSFER';
export type TargetRole = 'SELF' | 'MANAGER' | 'MENTOR' | 'PEER';

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInMinutes: number;
  userId: string;
  email: string;
  fullName: string;
  role: Role;
}

export interface MeResponse {
  id: string;
  email: string;
  fullName: string;
  role: Role;
}

export interface QuestionInput {
  text: string;
  type: QuestionType;
  options: string[] | null;
  required: boolean;
}

export interface QuestionDto {
  id: string;
  text: string;
  type: QuestionType;
  options: string[] | null;
  required: boolean;
  orderIndex: number;
}

export interface Survey {
  id: string;
  title: string;
  description: string | null;
  status: SurveyStatus;
  authorName: string;
  templateId: string | null;
  startDate: string;
  endDate: string;
  autoDeleteDays: number | null;
  deleteAfterExport: boolean;
  anonymous: boolean;
  is360: boolean;
  targetEmployeeId: string | null;
  targetEmployeeName: string | null;
  createdAt: string;
  launchedAt: string | null;
  questionsCount: number;
  invitedCount: number;
  completedCount: number;
  questions: QuestionDto[];
}

export interface CreateSurveyRequest {
  title: string;
  description: string | null;
  startDate: string;
  endDate: string;
  templateId: string | null;
  questions: QuestionInput[] | null;
  autoDeleteDays: number | null;
  deleteAfterExport: boolean;
  anonymous: boolean;
  is360: boolean;
  targetEmployeeId: string | null;
  status?: SurveyStatus;
}

export type ParticipantOption = Pick<Employee, 'id' | 'fullName' | 'department'>;

export interface Employee {
  id: string;
  fullName: string;
  firstName: string;
  email: string;
  position: string;
  role: Role;
  departmentId: string | null;
  department: string | null;
  managerId: string | null;
  managerName: string | null;
  mentorId: string | null;
  mentorName: string | null;
  hireDate: string | null;
  active: boolean;
}

export interface Department {
  id: string;
  name: string;
  parentId: string | null;
  parentName: string | null;
}

export interface Template {
  id: string;
  title: string;
  description: string | null;
  authorName: string;
  status: TemplateStatus;
  questionsCount: number;
  updatedAt: string;
  questions: QuestionDto[];
}

export interface TextAnswer {
  value: string;
  respondentName: string | null;
}

export interface QuestionResult {
  questionId: string;
  text: string;
  type: QuestionType;
  answersCount: number;
  distribution: Record<string, number>;
  average: number | null;
  textAnswers: TextAnswer[];
}

export interface CategoryResult {
  category: EvaluatorCategory;
  invited: number;
  completed: number;
  average: number | null;
  questions: QuestionResult[];
}

export interface ResultSummary {
  surveyId: string;
  title: string;
  status: SurveyStatus;
  startDate: string;
  endDate: string;
  invited: number;
  completed: number;
  completionRate: number;
  averageRating: number | null;
  is360: boolean;
  createdAt: string;
}

export interface ResultDetail {
  surveyId: string;
  title: string;
  description: string | null;
  status: SurveyStatus;
  startDate: string;
  endDate: string;
  anonymous: boolean;
  is360: boolean;
  targetEmployeeName: string | null;
  invited: number;
  completed: number;
  completionRate: number;
  averageRating: number | null;
  questions: QuestionResult[];
  categories: CategoryResult[];
}

export interface Invitation {
  id: string;
  employeeId: string;
  employeeName: string;
  email: string;
  token: string;
  status: InvitationStatus;
  evaluatorCategory: EvaluatorCategory | null;
  invitedAt: string;
  sentAt: string | null;
  remindedAt: string | null;
  completedAt: string | null;
}

export interface MyInvitation {
  invitationId: string;
  surveyId: string;
  surveyTitle: string;
  token: string;
  status: InvitationStatus;
  endDate: string;
  completedAt: string | null;
}

export interface PublicQuestion {
  id: string;
  text: string;
  type: QuestionType;
  options: string[] | null;
  required: boolean;
}

export interface PublicSurvey {
  surveyId: string;
  invitationId: string;
  surveyTitle: string;
  description: string | null;
  startDate: string;
  endDate: string;
  anonymous: boolean;
  participantName: string;
  questions: PublicQuestion[];
}

export interface Rule {
  id: string;
  name: string;
  eventType: EventType;
  templateId: string;
  templateTitle: string;
  targetRole: TargetRole;
  offsetDays: number | null;
  active: boolean;
  authorName: string;
  createdAt: string;
}

export interface Settings {
  publicBaseUrl: string;
  mailEnabled: boolean;
  retentionDays: number;
  reminderDays: number;
  webhookConfigured: boolean;
  seedEnabled: boolean;
}

export interface MailLog {
  id: string;
  invitationId: string | null;
  surveyId: string | null;
  recipientEmail: string;
  type: string;
  status: string;
  error: string | null;
  createdAt: string;
}

export interface AuditLog {
  id: string;
  actorId: string | null;
  actorRole: string | null;
  action: string;
  entityType: string | null;
  entityId: string | null;
  details: string | null;
  createdAt: string;
}

export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

function authHeaders(extra?: HeadersInit): HeadersInit {
  const token = tokenStore.get();
  return {
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...extra,
  };
}

async function parseError(response: Response): Promise<string> {
  try {
    const data = await response.json();
    if (typeof data === 'string') return data;
    return data.message ?? data.error ?? `Ошибка ${response.status}`;
  } catch {
    return (await response.text()) || `Ошибка ${response.status}`;
  }
}

export async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: authHeaders({
      ...(options.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...(options.headers ?? {}),
    }),
  });

  if (response.status === 401) {
    tokenStore.clear();
    if (!window.location.pathname.startsWith('/login') && !window.location.pathname.startsWith('/take/')) {
      window.location.assign('/login');
    }
  }

  if (!response.ok) {
    throw new ApiError(response.status, await parseError(response));
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export async function download(path: string, options: RequestInit = {}): Promise<void> {
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: authHeaders(options.headers),
  });
  if (!response.ok) {
    throw new ApiError(response.status, await parseError(response));
  }
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const utf8Match = disposition.match(/filename\*=UTF-8''([^;]+)/i);
  const plainMatch = disposition.match(/filename="?([^";]+)"?/i);
  const filename = utf8Match ? decodeURIComponent(utf8Match[1]) : plainMatch ? plainMatch[1] : 'report';
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export const api = {
  login: (email: string, password: string) =>
    request<LoginResponse>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),
  me: () => request<MeResponse>('/auth/me'),

  surveys: (search?: string) =>
    request<Survey[]>(`/surveys${search ? `?search=${encodeURIComponent(search)}` : ''}`),
  survey: (id: string) => request<Survey>(`/surveys/${id}`),
  createSurvey: (body: CreateSurveyRequest) =>
    request<Survey>('/surveys', { method: 'POST', body: JSON.stringify(body) }),
  launchSurvey: (
    id: string,
    participants: { employeeId: string; category: EvaluatorCategory }[],
    sendEmails = true,
  ) =>
    request<{ surveyId: string; status: SurveyStatus; invitationsGenerated: number; emailsQueued: boolean }>(
      `/surveys/${id}/launch`,
      { method: 'POST', body: JSON.stringify({ participants, sendEmails }) },
    ),
  deleteSurvey: (id: string) => request<void>(`/surveys/${id}`, { method: 'DELETE' }),
  invitations: (surveyId: string) => request<Invitation[]>(`/surveys/${surveyId}/invitations`),
  myHistory: () => request<MyInvitation[]>('/surveys/my-history'),

  templates: (includeArchived = false) =>
    request<Template[]>(`/templates?includeArchived=${includeArchived}`),
  createTemplate: (body: { title: string; description: string | null; questions: QuestionInput[] }) =>
    request<Template>('/templates', { method: 'POST', body: JSON.stringify(body) }),
  updateTemplate: (id: string, body: { title: string; description: string | null; questions: QuestionInput[] }) =>
    request<Template>(`/templates/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  archiveTemplate: (id: string) =>
    request<{ id: string; status: TemplateStatus }>(`/templates/${id}/archive`, { method: 'POST' }),

  participants: () => request<ParticipantOption[]>('/employees/participants'),
  employees: (search?: string, department?: string) => {
    const params = new URLSearchParams();
    if (search) params.set('search', search);
    if (department) params.set('department', department);
    const query = params.toString();
    return request<Employee[]>(`/employees${query ? `?${query}` : ''}`);
  },
  departments: () => request<Department[]>('/employees/departments'),
  importEmployees: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return request<{ total: number; created: number; updated: number; skipped: number; errors: string[] }>(
      '/employees/import',
      { method: 'POST', body: form },
    );
  },
  importTemplate: () => download('/employees/import/template'),

  results: () => request<ResultSummary[]>('/results'),
  result: (surveyId: string) => request<ResultDetail>(`/results/${surveyId}`),
  exportReport: (surveyId: string, format: 'DOCX' | 'PDF') =>
    download(`/results/${surveyId}/export?format=${format}`),
  exportAndDelete: (surveyId: string, format: 'DOCX' | 'PDF') =>
    download(`/results/${surveyId}/export?format=${format}&delete=true`, { method: 'POST' }),

  publicSurvey: (token: string) => request<PublicSurvey>(`/public/surveys/take/${token}`),
  submitPublicSurvey: (token: string, answers: { questionId: string; value: string | null; values: string[] | null }[]) =>
    request<{ message: string; surveyTitle: string }>(`/public/surveys/take/${token}`, {
      method: 'POST',
      body: JSON.stringify({ answers }),
    }),

  rules: () => request<Rule[]>('/rules'),
  createRule: (body: {
    name: string;
    eventType: EventType;
    templateId: string;
    targetRole: TargetRole;
    offsetDays: number | null;
    active: boolean;
  }) => request<Rule>('/rules', { method: 'POST', body: JSON.stringify(body) }),
  disableRule: (id: string) => request<Rule>(`/rules/${id}/disable`, { method: 'POST' }),

  settings: () => request<Settings>('/settings'),
  updateSettings: (body: { retentionDays?: number; reminderDays?: number }) =>
    request<Settings>('/settings', { method: 'PATCH', body: JSON.stringify(body) }),

  mailLogs: () => request<MailLog[]>('/mail-logs'),
  auditLogs: () => request<AuditLog[]>('/audit'),
  events: () => request<unknown[]>('/events'),
  runJob: (name: string) => request<{ job: string; status: string; message: string }>(`/admin/jobs/${name}`, { method: 'POST' }),
};

export const formatDate = (value: string | null | undefined) =>
  value ? new Date(value).toLocaleDateString('ru-RU') : '—';

export const formatDateTime = (value: string | null | undefined) =>
  value ? new Date(value).toLocaleString('ru-RU') : '—';

export const STATUS_LABELS: Record<SurveyStatus, string> = {
  DRAFT: 'Черновик',
  READY: 'Готов к запуску',
  ACTIVE: 'Активен',
  COMPLETED: 'Завершён',
  EXPIRED: 'Просрочен',
};

export const QUESTION_TYPE_LABELS: Record<QuestionType, string> = {
  SINGLE_CHOICE: 'Один вариант',
  MULTIPLE_CHOICE: 'Несколько вариантов',
  TEXT: 'Текстовый ответ',
  SCALE: 'Шкала 1–10',
  YES_NO: 'Да / Нет',
};

export const EVENT_TYPE_LABELS: Record<EventType, string> = {
  NEWBIE_2_DAYS: 'Новичок: 2 дня',
  NEWBIE_1_MONTH: 'Новичок: 1 месяц',
  NEWBIE_3_MONTHS: 'Новичок: 3 месяца',
  NEWBIE_6_MONTHS: 'Новичок: 6 месяцев',
  NEWBIE_1_YEAR: 'Новичок: 1 год',
  CERTIFICATION_PASSED: 'Аттестация пройдена',
  MENTOR_FEEDBACK: 'Обратная связь наставнику',
  TRANSFER: 'Перевод сотрудника',
};

export const TARGET_ROLE_LABELS: Record<TargetRole, string> = {
  SELF: 'Сам сотрудник',
  MANAGER: 'Руководитель',
  MENTOR: 'Наставник',
  PEER: 'Коллеги',
};

export const CATEGORY_LABELS: Record<EvaluatorCategory, string> = {
  SELF: 'Самооценка',
  MANAGER: 'Руководитель',
  PEER: 'Коллеги',
  SUBORDINATE: 'Подчинённые',
};
