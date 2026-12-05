import { useState } from 'react';
import { Download, FileSpreadsheet, Upload, CheckCircle2, AlertTriangle, MinusCircle } from 'lucide-react';
import api, { downloadFile, errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../components/Toast';
import { PageHeader, StatCard } from '../components/ui';

const COLUMNS = ['Name', 'Roll No', 'email id', 'Branch', 'Mobile No'];
const OUTCOME = {
  CREATED: ['bg-teal-100 text-teal-700', CheckCircle2],
  SKIPPED: ['bg-amber-100 text-amber-700', MinusCircle],
  ERROR: ['bg-rose-100 text-rose-700', AlertTriangle],
};

export default function StudentImport() {
  const { user } = useAuth();
  const toast = useToast();
  const [file, setFile] = useState(null);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);
  const [filter, setFilter] = useState('ALL');

  const choose = (f) => {
    if (!f) return;
    if (!/\.(xlsx|xls)$/i.test(f.name)) { toast.error('Please choose an .xlsx or .xls file'); return; }
    setFile(f);
    setResult(null);
  };

  const upload = async () => {
    setBusy(true);
    try {
      const fd = new FormData();
      fd.append('file', file);
      const { data } = await api.post('/import/students', fd);
      setResult(data);
      if (data.created > 0) toast.success(`${data.created} student account(s) created`);
      if (data.skipped + data.errors > 0) toast.info(`${data.skipped} skipped, ${data.errors} with errors – see the table below`);
      if (data.totalRowsRead === 0) toast.info('No data rows found under the header');
    } catch (err) {
      toast.error(errorMessage(err, 'Upload failed'));
    } finally { setBusy(false); }
  };

  const rows = result ? result.rows.filter((r) => filter === 'ALL' || r.outcome === filter) : [];

  return (
    <div>
      <PageHeader title="Student bulk upload (Excel)"
        subtitle={user.role === 'HOD' ? `Rows must belong to your department (${user.departmentCode}).` : 'Import students for any branch.'}>
        <button className="btn-outline" onClick={() => downloadFile('/import/students/template', 'campusresolve-students-template.xlsx').catch((e) => toast.error(errorMessage(e)))}>
          <Download size={16} />Sample template
        </button>
      </PageHeader>

      <div className="card mb-6 p-6">
        <p className="mb-3 text-sm text-slate-600">The first sheet must have these exact column headers:</p>
        <div className="mb-5 flex flex-wrap gap-2">
          {COLUMNS.map((c) => <code key={c} className="rounded bg-navy px-2 py-1 text-xs text-white">{c}</code>)}
        </div>
        <label
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => { e.preventDefault(); choose(e.dataTransfer.files?.[0]); }}
          className="flex cursor-pointer flex-col items-center justify-center gap-2 rounded-xl border-2 border-dashed border-slate-300 p-10 text-center hover:border-teal">
          <FileSpreadsheet size={36} className="text-teal" />
          <span className="font-medium text-navy">{file ? file.name : 'Drop an Excel file here or click to browse'}</span>
          <span className="text-xs text-slate-400">.xlsx or .xls · imported students get a default password and must change it at first login</span>
          <input type="file" className="hidden" accept=".xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel"
            onChange={(e) => { choose(e.target.files?.[0]); e.target.value = ''; }} />
        </label>
        <div className="mt-4 flex justify-end">
          <button className="btn-primary" disabled={!file || busy} onClick={upload}><Upload size={16} />{busy ? 'Uploading…' : 'Upload & import'}</button>
        </div>
      </div>

      {result && (
        <>
          <div className="mb-4 grid gap-4 sm:grid-cols-3">
            <StatCard icon={FileSpreadsheet} label="Total rows read" value={result.totalRowsRead} tone="navy" />
            <StatCard icon={CheckCircle2} label="Created" value={result.created} />
            <StatCard icon={AlertTriangle} label="Skipped / errors" value={`${result.skipped} / ${result.errors}`} tone="amber" />
          </div>
          <div className="card">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 px-4 py-3">
              <h3 className="font-semibold text-navy">Row results – {result.fileName}</h3>
              <div className="flex gap-1">
                {['ALL', 'CREATED', 'SKIPPED', 'ERROR'].map((f) => (
                  <button key={f} onClick={() => setFilter(f)} className={`rounded-full px-3 py-1 text-xs font-medium ${filter === f ? 'bg-navy text-white' : 'bg-slate-100 text-slate-600'}`}>{f}</button>
                ))}
              </div>
            </div>
            <div className="max-h-[480px] overflow-auto">
              <table className="min-w-full divide-y divide-slate-100">
                <thead className="sticky top-0 bg-slate-50">
                  <tr><th className="th">Row</th><th className="th">Name</th><th className="th">Roll No</th><th className="th">email id</th><th className="th">Branch</th><th className="th">Result</th><th className="th">Message</th></tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {rows.map((r) => {
                    const [cls, Icon] = OUTCOME[r.outcome];
                    return (
                      <tr key={r.rowNumber}>
                        <td className="td">{r.rowNumber}</td><td className="td">{r.name}</td><td className="td font-mono text-xs">{r.rollNo}</td>
                        <td className="td">{r.email}</td><td className="td">{r.branch}</td>
                        <td className="td"><span className={`badge ${cls}`}><Icon size={12} />{r.outcome}</span></td>
                        <td className="td text-xs">{r.message}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
