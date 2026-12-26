import React, { useEffect, useRef, useState } from 'react';
import { Camera, Upload, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatPercent } from '../utils/format';

interface PendingSample {
  id: string;
  file: File | Blob;
  fileName: string;
  previewUrl: string;
}

const COLOR_OPTIONS = ['#1D4ED8', '#0F766E', '#059669', '#B45309', '#4338CA', '#BE123C'];

export const AddTemplateScreen: React.FC = () => {
  const { settings, createCategoryWithSamples, setActiveScreen, pushToast } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [ocrKeywords, setOcrKeywords] = useState('');
  const [color, setColor] = useState(COLOR_OPTIONS[0]);
  const [threshold, setThreshold] = useState(settings.defaultThreshold);
  const [pending, setPending] = useState<PendingSample[]>([]);
  const [saving, setSaving] = useState(false);

  // Live Camera capture state
  const [cameraOpen, setCameraOpen] = useState(false);
  const [cameraError, setCameraError] = useState<string | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);

  const stopCamera = () => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((tr) => tr.stop());
      streamRef.current = null;
    }
    setCameraOpen(false);
  };

  useEffect(() => {
    return () => {
      stopCamera();
      pending.forEach((p) => URL.revokeObjectURL(p.previewUrl));
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleOpenCamera = async () => {
    setCameraError(null);
    try {
      if (!navigator.mediaDevices?.getUserMedia) {
        setCameraError(
          lang === 'ar'
            ? 'الكاميرا غير متاحة في هذا المتصفح. استخدم اختيار الملفات بدلاً من ذلك.'
            : 'Camera access is not available in this browser. Use file selection instead.',
        );
        return;
      }
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
        audio: false,
      });
      streamRef.current = stream;
      setCameraOpen(true);
      requestAnimationFrame(() => {
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          void videoRef.current.play();
        }
      });
    } catch {
      setCameraError(
        lang === 'ar'
          ? 'تم رفض إذن الكاميرا أو لا توجد كاميرا متصلة.'
          : 'Camera permission was denied or no camera device was found.',
      );
    }
  };

  const captureFrame = () => {
    const video = videoRef.current;
    if (!video) return;
    const canvas = document.createElement('canvas');
    canvas.width = video.videoWidth || 640;
    canvas.height = video.videoHeight || 480;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    canvas.toBlob(
      (blob) => {
        if (!blob) return;
        const fileName = `camera-sample-${Date.now()}.jpg`;
        const previewUrl = URL.createObjectURL(blob);
        setPending((prev) => [
          ...prev,
          { id: `${Date.now()}-${Math.random()}`, file: blob, fileName, previewUrl },
        ]);
        stopCamera();
      },
      'image/jpeg',
      0.9,
    );
  };

  const handleFilesSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (!e.target.files) return;
    const additions: PendingSample[] = Array.from(e.target.files)
      .filter((f) => f.type.startsWith('image/'))
      .map((file) => ({
        id: `${Date.now()}-${Math.random()}`,
        file,
        fileName: file.name,
        previewUrl: URL.createObjectURL(file),
      }));
    setPending((prev) => [...prev, ...additions]);
    e.target.value = '';
  };

  const removePending = (id: string) => {
    setPending((prev) => {
      const target = prev.find((p) => p.id === id);
      if (target) URL.revokeObjectURL(target.previewUrl);
      return prev.filter((p) => p.id !== id);
    });
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      pushToast(lang === 'ar' ? 'أدخل اسم التصنيف' : 'Please enter a category name', 'warning');
      return;
    }
    if (pending.length === 0) {
      pushToast(
        lang === 'ar' ? 'أضف صورة مرجعية واحدة على الأقل' : 'Please add at least one sample image',
        'warning',
      );
      return;
    }
    setSaving(true);
    try {
      await createCategoryWithSamples(
        name,
        description,
        color,
        threshold,
        pending.map((p) => ({ file: p.file, fileName: p.fileName, ocrText: ocrKeywords })),
      );
      pending.forEach((p) => URL.revokeObjectURL(p.previewUrl));
      setPending([]);
      setName('');
      setDescription('');
      setOcrKeywords('');
      setActiveScreen('categories');
    } catch {
      pushToast(
        lang === 'ar' ? 'تعذر تحليل الصور المرجعية' : 'Failed analyzing reference sample images',
        'error',
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
          {t.images.addTemplate}
        </h1>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          {lang === 'ar'
            ? 'قدّم عينة أو عدة عينات مرجعية ليحللها المحرك محلياً ويستخرج خصائصها البصرية.'
            : 'Provide one or more reference images. VaultLens extracts visual embeddings locally to match similar, cropped, resized, and compressed images.'}
        </p>
      </div>

      <form
        onSubmit={(e) => void handleSubmit(e)}
        className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900"
      >
        <div>
          <label className="block text-sm font-medium text-slate-700 dark:text-slate-200">
            {lang === 'ar' ? 'اسم التصنيف' : 'Category Name'} *
          </label>
          <input
            type="text"
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder={lang === 'ar' ? 'مثال: إيصالات المتاجر' : 'e.g., Retail Receipts'}
            className="mt-1.5 min-h-[42px] w-full rounded-lg border border-slate-200 bg-white px-3.5 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 dark:text-slate-200">
            {lang === 'ar' ? 'الوصف (اختياري)' : 'Description (optional)'}
          </label>
          <input
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder={
              lang === 'ar'
                ? 'فواتير الشراء الحرارية ولقطات التأكيد'
                : 'Printed receipts, barcodes, or screenshot layouts'
            }
            className="mt-1.5 min-h-[42px] w-full rounded-lg border border-slate-200 bg-white px-3.5 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 dark:text-slate-200">
            {lang === 'ar' ? 'كلمات مفتاحية نصية (اختياري)' : 'Reference Text / Keywords (optional)'}
          </label>
          <input
            type="text"
            value={ocrKeywords}
            onChange={(e) => setOcrKeywords(e.target.value)}
            placeholder={
              lang === 'ar'
                ? 'فاتورة، الإجمالي، الضريبة، رقم المرجع'
                : 'invoice, total, subtotal, VAT, receipt'
            }
            className="mt-1.5 min-h-[42px] w-full rounded-lg border border-slate-200 bg-white px-3.5 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <div className="flex items-center justify-between text-xs">
              <span className="font-medium text-slate-700 dark:text-slate-200">
                {lang === 'ar' ? 'حد التطابق المطلوب' : 'Similarity Threshold'}
              </span>
              <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-white">
                {formatPercent(threshold)}
              </span>
            </div>
            <input
              type="range"
              min={0.5}
              max={0.95}
              step={0.01}
              value={threshold}
              onChange={(e) => setThreshold(Number.parseFloat(e.target.value))}
              className="mt-2.5 h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-slate-200 accent-blue-700 dark:bg-slate-700 dark:accent-blue-500"
            />
          </div>

          <div>
            <span className="block text-xs font-medium text-slate-700 dark:text-slate-200">
              {lang === 'ar' ? 'لون التصنيف' : 'Accent Color'}
            </span>
            <div className="mt-2 flex items-center gap-2">
              {COLOR_OPTIONS.map((hex) => (
                <button
                  key={hex}
                  type="button"
                  onClick={() => setColor(hex)}
                  className={`h-7 w-7 rounded-full transition-transform ${
                    color === hex ? 'scale-110 ring-2 ring-slate-900 ring-offset-2 dark:ring-white dark:ring-offset-slate-900' : ''
                  }`}
                  style={{ backgroundColor: hex }}
                  aria-label={`Color ${hex}`}
                />
              ))}
            </div>
          </div>
        </div>

        {/* Sample Upload & Camera Controls */}
        <div className="border-t border-slate-100 pt-5 dark:border-slate-800">
          <span className="block text-sm font-medium text-slate-700 dark:text-slate-200">
            {lang === 'ar' ? 'الصور المرجعية' : 'Reference Samples'} ({pending.length})
          </span>
          <div className="mt-3 flex flex-wrap gap-2.5">
            <label className="inline-flex min-h-[42px] cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700">
              <Upload className="h-4 w-4" />
              {lang === 'ar' ? 'اختيار من المعرض' : 'Select from Gallery'}
              <input
                type="file"
                accept="image/*"
                multiple
                className="hidden"
                onChange={handleFilesSelected}
              />
            </label>
            <button
              type="button"
              onClick={() => (cameraOpen ? stopCamera() : void handleOpenCamera())}
              className="inline-flex min-h-[42px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700"
            >
              <Camera className="h-4 w-4" />
              {cameraOpen
                ? t.common.close
                : lang === 'ar'
                  ? 'التقاط بالكاميرا'
                  : 'Capture with Camera'}
            </button>
          </div>

          {cameraError && (
            <p className="mt-2.5 text-xs text-red-600 dark:text-red-400">{cameraError}</p>
          )}

          {cameraOpen && (
            <div className="mt-4 overflow-hidden rounded-xl border border-slate-200 bg-black dark:border-slate-700">
              <video ref={videoRef} playsInline muted className="max-h-72 w-full object-cover" />
              <div className="flex justify-center gap-3 bg-slate-900 p-3">
                <button
                  type="button"
                  onClick={captureFrame}
                  className="min-h-[40px] rounded-lg bg-blue-600 px-5 py-2 text-sm font-medium text-white hover:bg-blue-500"
                >
                  {lang === 'ar' ? 'التقاط العينة' : 'Capture Sample'}
                </button>
              </div>
            </div>
          )}

          {pending.length > 0 && (
            <div className="mt-4 grid grid-cols-3 gap-3 sm:grid-cols-4">
              {pending.map((item) => (
                <div
                  key={item.id}
                  className="relative aspect-square overflow-hidden rounded-xl border border-slate-200 bg-slate-100 dark:border-slate-700 dark:bg-slate-800"
                >
                  <img
                    src={item.previewUrl}
                    alt={item.fileName}
                    className="h-full w-full object-cover"
                  />
                  <button
                    type="button"
                    onClick={() => removePending(item.id)}
                    className="absolute top-1.5 end-1.5 flex h-7 w-7 items-center justify-center rounded-md bg-black/70 text-white"
                    aria-label="Remove"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="flex items-center justify-end gap-2.5 border-t border-slate-100 pt-5 dark:border-slate-800">
          <button
            type="button"
            onClick={() => setActiveScreen('categories')}
            className="min-h-[42px] rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            {t.common.cancel}
          </button>
          <button
            type="submit"
            disabled={saving}
            className="min-h-[42px] rounded-lg bg-blue-700 px-5 py-2 text-sm font-medium text-white hover:bg-blue-800 disabled:opacity-60 dark:bg-blue-600 dark:hover:bg-blue-500"
          >
            {saving
              ? lang === 'ar'
                ? 'جارٍ التحليل والحفظ...'
                : 'Analyzing & Saving...'
              : lang === 'ar'
                ? 'حفظ القالب وبدء المطابقة'
                : 'Save Template & Match'}
          </button>
        </div>
      </form>
    </div>
  );
};
