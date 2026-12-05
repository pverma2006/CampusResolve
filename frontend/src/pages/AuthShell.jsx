import { ShieldCheck } from 'lucide-react';

export default function AuthShell({ title, subtitle, children }) {
  return (
    <div className="flex min-h-screen">
      <div className="hidden w-1/2 flex-col justify-between bg-navy p-12 text-white lg:flex">
        <div className="flex items-center gap-2">
          <div className="rounded-lg bg-teal p-2"><ShieldCheck /></div>
          <span className="text-xl font-bold">CampusResolve</span>
        </div>
        <div>
          <h2 className="text-4xl font-bold leading-tight">Every grievance heard.<br /><span className="text-teal">Every voice protected.</span></h2>
          <p className="mt-4 max-w-md text-slate-300">
            Raise complaints openly or anonymously, track them against clear deadlines, and reach faculty without revealing who you are.
            Ragging, harassment and abuse go straight to the Higher Authority.
          </p>
        </div>
        <p className="text-sm text-slate-500">College Grievance Redressal System</p>
      </div>
      <div className="flex flex-1 items-center justify-center p-6">
        <div className="w-full max-w-md">
          <h1 className="text-2xl font-bold text-navy">{title}</h1>
          <p className="mb-6 mt-1 text-sm text-slate-500">{subtitle}</p>
          {children}
        </div>
      </div>
    </div>
  );
}
