import { useEffect, useRef, useState } from 'react';
import { api } from '../lib/api';

const STARTERS = [
  "What's still missing before I can submit?",
  'Help me write the requirements and how the solution meets them.',
  'What should my architecture diagram show?',
  'What should I ask the vendor about AI and our data?',
];

/**
 * A chat that helps the requester fill in the form. It is only shown when the server has an
 * assistant configured, and it sends the questions and the current draft, nothing else.
 */
export default function AssistantPanel({ getDraft }) {
  const [status, setStatus] = useState(null);
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const end = useRef(null);

  useEffect(() => {
    api.assistantStatus().then(setStatus).catch(() => setStatus({ enabled: false }));
  }, []);

  useEffect(() => {
    end.current?.scrollIntoView?.({ block: 'end' });
  }, [messages, busy]);

  if (!status?.enabled) return null;

  async function ask(text) {
    const question = text.trim();
    if (!question || busy) return;
    const next = [...messages, { role: 'user', content: question }];
    setMessages(next);
    setInput('');
    setBusy(true);
    setError(null);
    try {
      const res = await api.assistantChat(next, getDraft());
      setMessages([...next, { role: 'assistant', content: res.reply }]);
      setStatus((s) => ({ ...s, remainingToday: res.remainingToday }));
    } catch (err) {
      setError(err.message);
      setMessages(messages);
      setInput(question);
    } finally {
      setBusy(false);
    }
  }

  if (!open) {
    return (
      <button type="button" className="btn-primary fixed bottom-24 right-6 z-30 shadow-lg" onClick={() => setOpen(true)}>
        Ask the assistant
      </button>
    );
  }

  return (
    <aside className="fixed inset-y-0 right-0 z-40 flex w-full max-w-md flex-col border-l border-slate-200 bg-white shadow-xl"
      aria-label="Request assistant">
      <div className="flex items-start justify-between gap-3 border-b border-slate-200 p-4">
        <div>
          <h2 className="font-semibold">Request assistant</h2>
          <p className="mt-0.5 text-xs text-slate-500">
            Your questions and this draft are sent to {status.provider} to answer. Don't paste passwords, keys or real
            customer data. Answers can be wrong, so check them before you rely on them.
          </p>
        </div>
        <button type="button" className="btn-ghost !px-2 !py-1" aria-label="Close assistant" onClick={() => setOpen(false)}>✕</button>
      </div>

      <div className="flex-1 space-y-3 overflow-y-auto p-4" aria-live="polite">
        {messages.length === 0 && (
          <div className="space-y-2">
            <p className="text-sm text-slate-600">I can check what's missing, suggest wording and explain what reviewers look for.</p>
            {STARTERS.map((s) => (
              <button key={s} type="button" className="block w-full rounded-lg border border-slate-200 px-3 py-2 text-left text-sm text-slate-700 hover:border-indigo-400 hover:bg-indigo-50"
                onClick={() => ask(s)}>
                {s}
              </button>
            ))}
          </div>
        )}
        {messages.map((m, n) => (
          // Messages are only ever appended, so the position is a stable key.
          <div key={n} className={m.role === 'user' ? 'flex justify-end' : 'flex justify-start'}>
            <p className={`max-w-[85%] whitespace-pre-wrap rounded-2xl px-3 py-2 text-sm ${
              m.role === 'user' ? 'bg-indigo-600 text-white' : 'bg-slate-100 text-slate-800'}`}>
              {m.content}
            </p>
          </div>
        ))}
        {busy && <p className="text-sm text-slate-400">Thinking…</p>}
        {error && <p role="alert" className="rounded-lg bg-rose-50 p-2 text-sm text-rose-700">{error}</p>}
        <div ref={end} />
      </div>

      <form className="border-t border-slate-200 p-4" onSubmit={(e) => { e.preventDefault(); ask(input); }}>
        <textarea className="input min-h-16" aria-label="Ask the assistant" placeholder="Ask about any part of the form"
          maxLength={4000} value={input} onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
              e.preventDefault();
              ask(input);
            }
          }} />
        <div className="mt-2 flex items-center justify-between">
          <span className="text-xs text-slate-400">{status.remainingToday} questions left today</span>
          <button type="submit" className="btn-primary" disabled={busy || !input.trim()}>Send</button>
        </div>
      </form>
    </aside>
  );
}
