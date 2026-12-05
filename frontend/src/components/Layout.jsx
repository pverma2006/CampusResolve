import { useEffect, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard, FilePlus2, ListChecks, Inbox, MessagesSquare, Bell, FileSpreadsheet,
  Users, Settings2, ScrollText, TrendingUp, LogOut, KeyRound, ShieldCheck, Menu,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import api from '../api/client';
import { ROLE_LABEL } from '../utils/format';

const NAV = {
  STUDENT: [
    ['/dashboard', 'Dashboard', LayoutDashboard],
    ['/complaints/new', 'New Complaint', FilePlus2],
    ['/complaints/mine', 'My Complaints', ListChecks],
    ['/connect', 'Faculty Connect', MessagesSquare],
  ],
  FACULTY: [
    ['/dashboard', 'Dashboard', LayoutDashboard],
    ['/queue', 'My Queue', Inbox],
    ['/connect', 'Faculty Connect', MessagesSquare],
  ],
  HOD: [
    ['/dashboard', 'Dashboard', LayoutDashboard],
    ['/queue', 'Department Queue', Inbox],
    ['/connect', 'Faculty Connect', MessagesSquare],
    ['/import/students', 'Student Bulk Upload', FileSpreadsheet],
  ],
  ADMIN: [
    ['/dashboard', 'Dashboard', LayoutDashboard],
    ['/queue', 'All Complaints', Inbox],
    ['/admin/escalations', 'Escalations', TrendingUp],
    ['/import/students', 'Student Bulk Upload', FileSpreadsheet],
    ['/admin/users', 'Users', Users],
    ['/admin/reference', 'Departments & Categories', Settings2],
    ['/admin/audit', 'Audit Logs', ScrollText],
  ],
};

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [unread, setUnread] = useState(0);
  const [open, setOpen] = useState(false);

  useEffect(() => {
    let alive = true;
    const load = () => api.get('/notifications/unread-count').then((r) => alive && setUnread(r.data.count)).catch(() => {});
    load();
    const t = setInterval(load, 30000);
    return () => { alive = false; clearInterval(t); };
  }, []);

  const links = NAV[user.role] || [];
  const item = ({ isActive }) =>
    `flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition ${isActive ? 'bg-teal text-white' : 'text-slate-300 hover:bg-navy-800 hover:text-white'}`;

  return (
    <div className="flex min-h-screen">
      <aside className={`fixed inset-y-0 left-0 z-30 w-64 transform bg-navy p-4 transition lg:static lg:translate-x-0 ${open ? 'translate-x-0' : '-translate-x-full'}`}>
        <div className="mb-8 flex items-center gap-2 px-2">
          <div className="rounded-lg bg-teal p-1.5"><ShieldCheck size={20} className="text-white" /></div>
          <div>
            <p className="font-bold text-white">CampusResolve</p>
            <p className="text-xs text-slate-400">Grievance Redressal</p>
          </div>
        </div>
        <nav className="space-y-1" onClick={() => setOpen(false)}>
          {links.map(([to, text, Icon]) => (
            <NavLink key={to} to={to} className={item} end={to === '/dashboard'}><Icon size={18} />{text}</NavLink>
          ))}
          <NavLink to="/notifications" className={item}>
            <Bell size={18} />Notifications
            {unread > 0 && <span className="ml-auto rounded-full bg-red-500 px-2 text-xs text-white">{unread}</span>}
          </NavLink>
          <NavLink to="/change-password" className={item}><KeyRound size={18} />Change Password</NavLink>
        </nav>
      </aside>
      {open && <div className="fixed inset-0 z-20 bg-black/40 lg:hidden" onClick={() => setOpen(false)} />}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-slate-200 bg-white px-4 py-3 lg:px-8">
          <button className="lg:hidden" onClick={() => setOpen(true)} aria-label="Menu"><Menu /></button>
          <div className="hidden text-sm text-slate-500 lg:block">{user.departmentName || 'All departments'}</div>
          <div className="flex items-center gap-4">
            <button onClick={() => navigate('/notifications')} className="relative text-slate-500 hover:text-navy" aria-label="Notifications">
              <Bell size={20} />
              {unread > 0 && <span className="absolute -right-1.5 -top-1.5 h-4 min-w-4 rounded-full bg-red-500 px-1 text-[10px] font-bold text-white">{unread}</span>}
            </button>
            <div className="text-right">
              <p className="text-sm font-semibold text-navy">{user.fullName}</p>
              <p className="text-xs text-teal">{ROLE_LABEL[user.role]}</p>
            </div>
            <button onClick={() => { logout(); navigate('/login'); }} className="btn-outline px-3 py-1.5" title="Sign out"><LogOut size={16} /></button>
          </div>
        </header>
        {user.mustChangePassword && (
          <div className="bg-amber-50 px-8 py-2 text-sm text-amber-800">
            You are using a default password. <NavLink to="/change-password" className="font-semibold underline">Change it now</NavLink>.
          </div>
        )}
        <main className="flex-1 p-4 lg:p-8"><Outlet /></main>
      </div>
    </div>
  );
}
