import { Box } from '@mui/material';
import { Outlet } from 'react-router-dom';
import { Sidebar } from './Sidebar';

export const Layout = () => {
  return (
    <Box sx={{ display: 'flex', height: '100vh' }}>
      <Sidebar />
      <Box component="main" sx={{ flexGrow: 1, p: 5, backgroundColor: '#FFFFFF', overflow: 'auto' }}>
        {}
        <Outlet />
      </Box>
    </Box>
  );
};