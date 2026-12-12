import {
  Box,
  Button,
  Chip,
  Divider,
  Drawer,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Typography,
} from '@mui/material';
import { useLocation, useNavigate } from 'react-router-dom';
import DashboardIcon from '@mui/icons-material/Dashboard';
import AssignmentIcon from '@mui/icons-material/Assignment';
import PeopleIcon from '@mui/icons-material/People';
import BarChartIcon from '@mui/icons-material/BarChart';
import SettingsIcon from '@mui/icons-material/Settings';
import LogoutIcon from '@mui/icons-material/Logout';
import { useAuth } from '../lib/auth';
import type { Role } from '../lib/api';

const drawerWidth = 240;

const ROLE_LABELS: Record<Role, string> = {
  HR: 'HR-специалист',
  MANAGER: 'Руководитель',
  EMPLOYEE: 'Сотрудник',
};

export const Sidebar = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, logout } = useAuth();

  const allItems = [
    { text: 'Опросы', path: '/surveys', icon: <DashboardIcon />, roles: ['HR', 'MANAGER'] as Role[] },
    { text: 'Мои опросы', path: '/my', icon: <AssignmentIcon />, roles: ['HR', 'MANAGER', 'EMPLOYEE'] as Role[] },
    { text: 'Шаблоны', path: '/templates', icon: <AssignmentIcon />, roles: ['HR', 'MANAGER'] as Role[] },
    { text: 'Сотрудники', path: '/employees', icon: <PeopleIcon />, roles: ['HR', 'MANAGER'] as Role[] },
    { text: 'Результаты', path: '/results', icon: <BarChartIcon />, roles: ['HR', 'MANAGER'] as Role[] },
    { text: 'Настройки', path: '/settings', icon: <SettingsIcon />, roles: ['HR'] as Role[] },
  ];

  const menuItems = allItems.filter((item) => user && item.roles.includes(user.role));

  return (
    <Drawer
      variant="permanent"
      sx={{
        width: drawerWidth,
        flexShrink: 0,
        '& .MuiDrawer-paper': {
          width: drawerWidth,
          boxSizing: 'border-box',
          backgroundColor: '#F4F5F7',
          borderRight: 'none',
          display: 'flex',
          flexDirection: 'column',
        },
      }}
    >
      <Box sx={{ p: 3 }}>
        <Typography variant="h6" sx={{ fontWeight: 'bold' }}>Directum</Typography>
        <Typography variant="caption" color="text.secondary">Внутренние опросы</Typography>
      </Box>
      <List>
        {menuItems.map((item) => (
          <ListItemButton
            key={item.path}
            selected={location.pathname === item.path}
            onClick={() => navigate(item.path)}
          >
            <ListItemIcon>{item.icon}</ListItemIcon>
            <ListItemText primary={item.text} />
          </ListItemButton>
        ))}
      </List>
      <Box sx={{ mt: 'auto', p: 2 }}>
        <Divider sx={{ mb: 2 }} />
        {user && (
          <Box sx={{ mb: 1.5 }}>
            <Typography variant="body2" sx={{ fontWeight: 'bold' }}>{user.fullName}</Typography>
            <Chip size="small" label={ROLE_LABELS[user.role]} sx={{ mt: 0.5 }} />
          </Box>
        )}
        <Button
          fullWidth
          variant="outlined"
          size="small"
          startIcon={<LogoutIcon />}
          onClick={() => {
            logout();
            navigate('/login');
          }}
        >
          Выйти
        </Button>
      </Box>
    </Drawer>
  );
};
