import { ShieldCheck } from 'lucide-react';
import type { AppView } from '@/src/types/exam';
import { EasyPdfLogo } from './EasyPdfLogo';

interface AppHeaderProps {
  activeView: AppView;
  downloadCount: number;
  onNavigate: (view: AppView) => void;
}

export function AppHeader({ activeView, downloadCount, onNavigate }: AppHeaderProps) {
  const navItems: Array<{ id: AppView; label: string }> = [
    { id: 'home', label: 'Home' },
    { id: 'upload', label: 'Upload' },
    { id: 'downloads', label: downloadCount > 0 ? `Downloads (${downloadCount})` : 'Downloads' },
  ];

  return (
    <header className="sticky top-0 z-20 bg-light-surface border-b border-light-outline-variant">
      <div className="w-full max-w-5xl mx-auto px-page-margin md:px-6 py-gutter-md flex items-center justify-between gap-gutter-md">
        <EasyPdfLogo onClick={() => onNavigate('home')} />

        <nav aria-label="Desktop navigation" className="hidden md:flex items-center gap-6">
          {navItems.map((item) => {
            const isActive = activeView === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onNavigate(item.id)}
                aria-current={isActive ? 'page' : undefined}
                className={`py-1.5 text-label-lg whitespace-nowrap shrink-0 border-b-2 transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-2 rounded-t-sm ${
                  isActive
                    ? 'border-accent-orange text-accent-orange'
                    : 'border-transparent text-light-on-surface-variant hover:text-light-on-surface hover:border-light-outline-variant'
                }`}
              >
                {item.label}
              </button>
            );
          })}
        </nav>

        <span
          role="status"
          className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-light-surface-container-low border border-light-outline-variant text-light-primary font-label text-label-sm whitespace-nowrap shrink-0"
        >
          <ShieldCheck className="w-3.5 h-3.5 shrink-0" strokeWidth={2.2} aria-hidden="true" />
          <span>On-device</span>
        </span>
      </div>
    </header>
  );
}
