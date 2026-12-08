import { useState } from 'react';
import {
  Clock,
  FileText,
  FolderOpen,
  Pin,
  Settings,
} from 'lucide-react';
import { useEdgeNoteStore } from './hooks/useEdgeNoteStore';
import {
  AnimatedSplashScreen,
  EdgeNoteLogoSymbol,
  OpenTrashBinIcon,
} from './components/BrandSplash';
import { FloatingOverlay, FloatingOverlayMode } from './components/FloatingOverlay';
import {
  AllNotesView,
  FullNoteEditorView,
  HomeView,
  PinnedView,
  RecentView,
  SettingsView,
  TrashView,
} from './components/MainViews';
import { RegularNote } from './types/edgenote';

type ActiveRoute =
  | { name: 'notes' }
  | { name: 'pinned' }
  | { name: 'recent' }
  | { name: 'settings' }
  | { name: 'all_notes' }
  | { name: 'trash' }
  | { name: 'editor'; kind: 'regular' | 'quick'; id: string | null };

export default function App() {
  const store = useEdgeNoteStore();
  const [showSplash, setShowSplash] = useState(true);
  const [route, setRoute] = useState<ActiveRoute>({ name: 'notes' });
  const [overlayMode, setOverlayMode] = useState<FloatingOverlayMode>('HANDLE');
  const [toast, setToast] = useState<string | null>(null);

  const notify = (msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((curr) => (curr === msg ? null : curr));
    }, 2600);
  };

  const shareRegularNote = (note: RegularNote) => {
    const text = `${note.title || 'Untitled Note'}\n\n${note.content}`;
    if (navigator.share) {
      navigator.share({ title: note.title || 'EdgeNote', text }).catch(() => {});
    } else {
      navigator.clipboard?.writeText(text);
      notify('Note copied to clipboard for sharing');
    }
  };

  const navItems: { id: 'notes' | 'pinned' | 'recent' | 'settings'; label: string; icon: typeof FileText }[] = [
    { id: 'notes', label: 'Notes', icon: FileText },
    { id: 'pinned', label: 'Pinned', icon: Pin },
    { id: 'recent', label: 'Recent', icon: Clock },
    { id: 'settings', label: 'Settings', icon: Settings },
  ];

  return (
    <div
      style={{ fontSize: `${store.settings.fontSizeScale}rem` }}
      className="min-h-screen bg-[var(--edge-bg)] text-[var(--edge-text)] flex"
    >
      {showSplash && (
        <AnimatedSplashScreen ready onFinished={() => setShowSplash(false)} />
      )}
      {/* Desktop Navigation Rail */}
      <aside className="hidden lg:flex w-60 shrink-0 flex-col border-r border-[var(--edge-divider)] bg-[var(--edge-surface)] p-4 justify-between">
        <div className="space-y-6">
          <div className="px-2 pt-1 flex items-center gap-2.5">
            <EdgeNoteLogoSymbol className="w-8 h-8 shrink-0" />
            <div className="min-w-0">
              <div className="text-base font-bold tracking-tight text-[var(--edge-text)] leading-tight">
                EdgeNote
              </div>
              <div className="text-[10px] text-[var(--edge-muted)] truncate">
                Quick Notes. Always Within Reach.
              </div>
            </div>
          </div>

          <nav className="space-y-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = route.name === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setRoute({ name: item.id } as ActiveRoute)}
                  className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-[12px] text-sm font-medium transition-colors ${
                    active
                      ? 'bg-[#27365F] text-white'
                      : 'text-[var(--edge-muted)] hover:text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span>{item.label}</span>
                </button>
              );
            })}

            <div className="pt-2 mt-2 border-t border-[var(--edge-divider)] space-y-1">
              <button
                type="button"
                onClick={() => setRoute({ name: 'all_notes' })}
                className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-[12px] text-sm font-medium transition-colors ${
                  route.name === 'all_notes'
                    ? 'bg-[#27365F] text-white'
                    : 'text-[var(--edge-muted)] hover:text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5'
                }`}
              >
                <FolderOpen className="w-4 h-4 shrink-0" />
                <span>All Notes</span>
              </button>
              <button
                type="button"
                onClick={() => setRoute({ name: 'trash' })}
                className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-[12px] text-sm font-medium transition-colors ${
                  route.name === 'trash'
                    ? 'bg-[#27365F] text-white'
                    : 'text-[var(--edge-muted)] hover:text-[var(--edge-text)] hover:bg-black/5 dark:hover:bg-white/5'
                }`}
              >
                <OpenTrashBinIcon className="w-4 h-4 shrink-0" />
                <span>Trash</span>
              </button>
            </div>
          </nav>
        </div>

        {!store.settings.handleEnabled && (
          <button
            type="button"
            onClick={() => {
              store.updateSettings({ handleEnabled: true });
              notify('Floating Edge Handle enabled');
            }}
            className="w-full py-2.5 px-3 rounded-[12px] bg-[var(--edge-secondary)] border border-[var(--edge-divider)] text-xs font-medium text-[var(--edge-accent)] hover:border-[var(--edge-accent)] transition"
          >
            Enable Floating Handle
          </button>
        )}
      </aside>

      {/* Main Content Workspace */}
      <main className="flex-1 min-w-0">
        <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 pt-5 pb-16">
          {route.name === 'notes' && (
            <HomeView
              dailyNotes={store.dailyNotes}
              quickEntries={store.quickEntries}
              regularNotes={store.regularNotes}
              settings={store.settings}
              onOpenAllNotes={() => setRoute({ name: 'all_notes' })}
              onOpenPinned={() => setRoute({ name: 'pinned' })}
              onOpenTrash={() => setRoute({ name: 'trash' })}
              onCreateRegularNote={() =>
                setRoute({ name: 'editor', kind: 'regular', id: null })
              }
              onOpenEditor={(kind, id) =>
                setRoute({ name: 'editor', kind, id })
              }
              onOpenQuickPanel={() => setOverlayMode('QUICK_PANEL')}
              onTogglePinRegular={store.togglePinRegularNote}
              onDuplicateRegular={store.duplicateRegularNote}
              onTrashRegular={store.moveRegularNoteToTrash}
              onTogglePinQuick={store.togglePinQuickEntry}
              onDeleteQuick={store.deleteQuickEntry}
              onShareNote={shareRegularNote}
            />
          )}

          {route.name === 'pinned' && (
            <PinnedView
              notes={store.regularNotes}
              settings={store.settings}
              onOpenNote={(id) =>
                setRoute({ name: 'editor', kind: 'regular', id })
              }
              onTogglePin={store.togglePinRegularNote}
              onDuplicate={store.duplicateRegularNote}
              onTrash={store.moveRegularNoteToTrash}
              onShareNote={shareRegularNote}
            />
          )}

          {route.name === 'recent' && (
            <RecentView
              notes={store.regularNotes}
              settings={store.settings}
              onOpenNote={(id) =>
                setRoute({ name: 'editor', kind: 'regular', id })
              }
              onTogglePin={store.togglePinRegularNote}
              onDuplicate={store.duplicateRegularNote}
              onTrash={store.moveRegularNoteToTrash}
              onShareNote={shareRegularNote}
            />
          )}

          {route.name === 'all_notes' && (
            <AllNotesView
              notes={store.regularNotes}
              settings={store.settings}
              onBack={() => setRoute({ name: 'notes' })}
              onCreateNote={() =>
                setRoute({ name: 'editor', kind: 'regular', id: null })
              }
              onOpenNote={(id) =>
                setRoute({ name: 'editor', kind: 'regular', id })
              }
              onTogglePin={store.togglePinRegularNote}
              onDuplicate={store.duplicateRegularNote}
              onTrash={store.moveRegularNoteToTrash}
              onBulkTrash={store.bulkMoveToTrash}
              onShareNote={shareRegularNote}
            />
          )}

          {route.name === 'trash' && (
            <TrashView
              notes={store.regularNotes}
              onBack={() => setRoute({ name: 'notes' })}
              onRestore={store.restoreRegularNote}
              onDeletePermanent={store.deleteRegularNotePermanently}
              onBulkDeletePermanent={store.bulkDeletePermanently}
              onEmptyTrash={store.emptyTrash}
            />
          )}

          {route.name === 'editor' && (
            <FullNoteEditorView
              kind={route.kind}
              noteId={route.id}
              regularNotes={store.regularNotes}
              quickEntries={store.quickEntries}
              settings={store.settings}
              onUpdateSettings={store.updateSettings}
              onSaveRegular={store.saveRegularNote}
              onSaveQuick={store.saveQuickEntry}
              onDuplicateRegular={store.duplicateRegularNote}
              onTrashRegular={store.moveRegularNoteToTrash}
              onDeleteQuick={store.deleteQuickEntry}
              onBack={() => setRoute({ name: 'notes' })}
              onNotify={notify}
            />
          )}

          {route.name === 'settings' && (
            <SettingsView
              settings={store.settings}
              onUpdateSettings={store.updateSettings}
              onExportJson={store.exportBackupJson}
              onImportJson={store.importBackupJson}
              onClearAll={store.clearAllData}
              onNotify={notify}
            />
          )}
        </div>
      </main>

      {/* Mobile 4-Tab Bottom Navigation Bar */}
      {route.name !== 'editor' && (
        <nav className="lg:hidden fixed bottom-0 inset-x-0 z-40 h-16 bg-[var(--edge-surface)] border-t border-[var(--edge-divider)] grid grid-cols-4 items-center">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = route.name === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setRoute({ name: item.id } as ActiveRoute)}
                className={`h-full flex flex-col items-center justify-center gap-1 ${
                  active ? 'text-[var(--edge-accent)]' : 'text-[var(--edge-muted)]'
                }`}
              >
                <Icon className="w-5 h-5" />
                <span className="text-[11px] font-medium">{item.label}</span>
              </button>
            );
          })}
        </nav>
      )}

      {/* Interactive Floating Edge Handle + Quick Action Bar + Quick Note Panel */}
      <FloatingOverlay
        mode={overlayMode}
        onModeChange={setOverlayMode}
        settings={store.settings}
        onUpdateSettings={store.updateSettings}
        quickEntries={store.quickEntries}
        regularNotes={store.regularNotes}
        draft={store.draft}
        onSetDraft={store.setDraft}
        onSaveQuickEntry={store.saveQuickEntry}
        onSaveRegularNote={store.saveRegularNote}
        onNotify={notify}
      />

      {/* Feedback Toast */}
      {toast && (
        <div className="fixed bottom-20 lg:bottom-6 left-1/2 -translate-x-1/2 z-50 px-4 py-2.5 rounded-[14px] bg-[#27365F] text-white text-xs font-medium shadow-xl">
          {toast}
        </div>
      )}
    </div>
  );
}
