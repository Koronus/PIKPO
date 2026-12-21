import { useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  FormControl,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Snackbar,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import UploadFileIcon from '@mui/icons-material/UploadFile';
import DownloadIcon from '@mui/icons-material/Download';
import { api, formatDate, ROLE_LABELS } from '../lib/api';
import type { Department, Employee } from '../lib/api';
import { useAuth } from '../lib/auth';

interface ImportReport {
  total: number;
  created: number;
  updated: number;
  skipped: number;
  errors: string[];
}

export const EmployeesPage = () => {
  const { user } = useAuth();
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [search, setSearch] = useState('');
  const [department, setDepartment] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [importReport, setImportReport] = useState<ImportReport | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [employeeList, departmentList] = await Promise.all([
        api.employees(search || undefined, department || undefined),
        api.departments(),
      ]);
      setEmployees(employeeList);
      setDepartments(departmentList);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось загрузить сотрудников');
    } finally {
      setLoading(false);
    }
  }, [search, department]);

  useEffect(() => {
    const timer = window.setTimeout(() => void load(), 250);
    return () => window.clearTimeout(timer);
  }, [load]);

  const importFile = async (file: File) => {
    try {
      const report = await api.importEmployees(file);
      setImportReport(report);
      setNotice(`Импорт завершён: создано ${report.created}, обновлено ${report.updated}, пропущено ${report.skipped}`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось импортировать сотрудников');
    }
  };

  return (
    <>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', mb: 4 }}>
        <Box>
          <Typography variant="h5" sx={{ mb: 1, fontWeight: 'bold' }}>Сотрудники</Typography>
          <Typography variant="body2" color="text.secondary">
            Организационная структура, наставники и импорт из Excel
          </Typography>
        </Box>
        {user?.role === 'HR' && (
          <Box sx={{ display: 'flex', gap: 1 }}>
            <Button variant="outlined" startIcon={<DownloadIcon />} onClick={() => void api.importTemplate()}>
              Шаблон Excel
            </Button>
            <Button variant="contained" startIcon={<UploadFileIcon />} onClick={() => fileInput.current?.click()}>
              Импорт сотрудников
            </Button>
            <input
              ref={fileInput}
              type="file"
              hidden
              accept=".xlsx"
              onChange={(event) => {
                const file = event.target.files?.[0];
                if (file) void importFile(file);
                event.target.value = '';
              }}
            />
          </Box>
        )}
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {importReport && importReport.errors.length > 0 && (
        <Alert severity="warning" sx={{ mb: 2 }} onClose={() => setImportReport(null)}>
          <Typography variant="subtitle2">Предупреждения импорта:</Typography>
          {importReport.errors.slice(0, 10).map((line, index) => (
            <Typography key={index} variant="caption" sx={{ display: 'block' }}>{line}</Typography>
          ))}
        </Alert>
      )}

      <Paper variant="outlined" sx={{ p: 2, mb: 3, borderRadius: 2 }}>
        <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
          <TextField
            size="small"
            label="Поиск по имени или должности"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            sx={{ minWidth: 320 }}
          />
          <FormControl size="small" sx={{ minWidth: 240 }}>
            <InputLabel>Подразделение</InputLabel>
            <Select label="Подразделение" value={department} onChange={(event) => setDepartment(event.target.value)}>
              <MenuItem value="">Все подразделения</MenuItem>
              {departments.map((item) => (
                <MenuItem key={item.id} value={item.name}>{item.name}</MenuItem>
              ))}
            </Select>
          </FormControl>
        </Box>
      </Paper>

      <TableContainer component={Paper} variant="outlined" sx={{ borderRadius: 2 }}>
        <Table>
          <TableHead>
            <TableRow>
              <TableCell>Сотрудник</TableCell>
              <TableCell>Должность</TableCell>
              <TableCell>Подразделение</TableCell>
              <TableCell>Руководитель</TableCell>
              <TableCell>Наставник</TableCell>
              <TableCell>Дата приёма</TableCell>
              <TableCell>Роль</TableCell>
              <TableCell align="right">Статус</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={8} align="center" sx={{ py: 6 }}><CircularProgress size={28} /></TableCell>
              </TableRow>
            ) : employees.length === 0 ? (
              <TableRow>
                <TableCell colSpan={8} align="center" sx={{ py: 6, color: 'text.secondary' }}>
                  Сотрудники не найдены
                </TableCell>
              </TableRow>
            ) : (
              employees.map((employee) => (
                <TableRow key={employee.id} hover>
                  <TableCell>
                    <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{employee.fullName}</Typography>
                    <Typography variant="caption" color="text.secondary">{employee.email}</Typography>
                  </TableCell>
                  <TableCell>{employee.position}</TableCell>
                  <TableCell>{employee.department ?? '—'}</TableCell>
                  <TableCell>{employee.managerName ?? '—'}</TableCell>
                  <TableCell>{employee.mentorName ?? '—'}</TableCell>
                  <TableCell>{formatDate(employee.hireDate)}</TableCell>
                  <TableCell><Chip size="small" label={ROLE_LABELS[employee.role]} /></TableCell>
                  <TableCell align="right">
                    <Chip
                      size="small"
                      label={employee.active ? 'Активен' : 'Неактивен'}
                      color={employee.active ? 'success' : 'default'}
                    />
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </TableContainer>

      <Snackbar open={Boolean(notice)} autoHideDuration={5000} message={notice} onClose={() => setNotice(null)} />
    </>
  );
};
