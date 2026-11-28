import { Route, Routes } from 'react-router-dom';

export function AdminApp() {
  return (
    <Routes>
      <Route path="*" element={<div style={{ padding: 40 }}>Admin remote placeholder</div>} />
    </Routes>
  );
}

export default AdminApp;
