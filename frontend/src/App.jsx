import { Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import ProtectedRoute from './components/ProtectedRoute';
import Login from './pages/Login';
import Register from './pages/Register';
import Dashboard from './pages/Dashboard';
import NewComplaint from './pages/NewComplaint';
import MyComplaints from './pages/MyComplaints';
import Queue from './pages/Queue';
import ComplaintDetail from './pages/ComplaintDetail';
import FacultyConnect from './pages/FacultyConnect';
import Notifications from './pages/Notifications';
import StudentImport from './pages/StudentImport';
import ChangePassword from './pages/ChangePassword';
import Users from './pages/admin/Users';
import ReferenceData from './pages/admin/ReferenceData';
import AuditLogs from './pages/admin/AuditLogs';
import Escalations from './pages/admin/Escalations';

const guard = (el, roles) => <ProtectedRoute roles={roles}>{el}</ProtectedRoute>;

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route element={guard(<Layout />)}>
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="/complaints/new" element={guard(<NewComplaint />, ['STUDENT'])} />
        <Route path="/complaints/mine" element={guard(<MyComplaints />, ['STUDENT'])} />
        <Route path="/complaints/:id" element={<ComplaintDetail />} />
        <Route path="/queue" element={guard(<Queue />, ['FACULTY', 'HOD', 'ADMIN'])} />
        <Route path="/connect" element={guard(<FacultyConnect />, ['STUDENT', 'FACULTY', 'HOD'])} />
        <Route path="/notifications" element={<Notifications />} />
        <Route path="/change-password" element={<ChangePassword />} />
        <Route path="/import/students" element={guard(<StudentImport />, ['ADMIN', 'HOD'])} />
        <Route path="/admin/users" element={guard(<Users />, ['ADMIN'])} />
        <Route path="/admin/reference" element={guard(<ReferenceData />, ['ADMIN'])} />
        <Route path="/admin/audit" element={guard(<AuditLogs />, ['ADMIN'])} />
        <Route path="/admin/escalations" element={guard(<Escalations />, ['ADMIN'])} />
      </Route>
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}
