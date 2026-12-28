import { useEffect, useState } from 'react';
import { ImagePlus, Trash2, AlertCircle } from 'lucide-react';

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const MAX_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB

export default function ReportUpload({ file, onFileChange }) {
  const [previewUrl, setPreviewUrl] = useState('');
  const [validationError, setValidationError] = useState('');

  useEffect(() => {
    if (!file) {
      setPreviewUrl('');
      return undefined;
    }
    const url = URL.createObjectURL(file);
    setPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [file]);

  const handleSelected = (selected) => {
    setValidationError('');
    if (!selected) return;

    if (!ALLOWED_TYPES.includes(selected.type)) {
      setValidationError('Only JPEG, PNG, and WebP images are supported.');
      return;
    }
    if (selected.size > MAX_SIZE_BYTES) {
      setValidationError('Image exceeds the 10 MB upload limit.');
      return;
    }
    onFileChange(selected);
  };

  return (
    <div className="space-y-2.5">
      <label className="block text-xs font-semibold uppercase tracking-wider text-slate-300">
        Photographic Evidence
      </label>

      {!previewUrl || !file ? (
        <label className="flex flex-col items-center justify-center p-8 rounded-2xl border-2 border-dashed border-slate-700 hover:border-cyan-400/50 bg-navy-950/60 cursor-pointer transition text-center gap-2">
          <div className="w-11 h-11 rounded-xl bg-cyan-500/10 border border-cyan-400/20 flex items-center justify-center">
            <ImagePlus className="w-5 h-5 text-cyan-400" />
          </div>
          <p className="text-sm font-medium text-slate-200">
            Click to upload civic issue photo
          </p>
          <p className="text-xs text-slate-500">JPEG, PNG, or WebP up to 10 MB</p>
          <input
            type="file"
            accept="image/jpeg,image/png,image/webp"
            className="hidden"
            onClick={(e) => {
              e.target.value = '';
            }}
            onChange={(e) => handleSelected(e.target.files?.[0])}
          />
        </label>
      ) : (
        <div className="relative rounded-2xl overflow-hidden border border-slate-700 bg-navy-950">
          <img
            src={previewUrl}
            alt="Report preview"
            className="w-full max-h-72 object-cover"
          />
          <div className="p-3 bg-navy-900/90 flex items-center justify-between gap-2 text-xs">
            <span className="text-slate-300 truncate">
              {file?.name || 'Selected image'} ({(((file?.size || 0) / 1024 / 1024)).toFixed(2)} MB)
            </span>
            <button
              type="button"
              onClick={() => onFileChange(null)}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-rose-500/15 hover:bg-rose-500/25 text-rose-300 border border-rose-500/30 transition"
            >
              <Trash2 className="w-3.5 h-3.5" />
              Remove
            </button>
          </div>
        </div>
      )}

      {validationError && (
        <p className="text-xs text-rose-300 flex items-center gap-1.5">
          <AlertCircle className="w-3.5 h-3.5" />
          {validationError}
        </p>
      )}
    </div>
  );
}
