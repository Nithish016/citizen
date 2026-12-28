import { Loader2 } from 'lucide-react';

export default function LoadingState({ message = 'Loading civic intelligence data...' }) {
  return (
    <div className="glass-card p-8 flex flex-col items-center justify-center text-center gap-3">
      <Loader2 className="w-7 h-7 text-cyan-400 animate-spin" />
      <p className="text-sm text-slate-300">{message}</p>
    </div>
  );
}
