import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { MessageSquare, Trash2, Sparkles, ShieldCheck } from 'lucide-react';
import { assistantApi, tripApi } from '../../api';
import ChatPanel from '../../components/assistant/ChatPanel';
import { Alert } from '../../components/ui/primitives';
import { useConfig } from '../../context/ConfigContext';
import { relative } from '../../utils/format';

/** TravelMate AI - a concierge desk rather than a generic chatbot page. */
export default function Assistant() {
  const { geminiConfigured, geminiModel } = useConfig();
  const [params] = useSearchParams();
  const [conversations, setConversations] = useState([]);
  const [active, setActive] = useState(null);
  const [trips, setTrips] = useState([]);
  const [tripId, setTripId] = useState(params.get('tripId') || '');
  const initial = params.get('q') || undefined;

  const load = () => assistantApi.conversations().then(setConversations).catch(() => {});
  useEffect(() => { load(); tripApi.list().then(setTrips).catch(() => {}); }, []);

  const remove = async (id) => {
    await assistantApi.remove(id).catch(() => {});
    if (active === id) setActive(null);
    load();
  };

  return (
    <div className="concierge">
      <aside className="concierge-side">
        <div className="concierge-intro">
          <Sparkles size={22} />
          <h1>TravelMate AI</h1>
          <p>A concierge that knows your trip. {geminiConfigured ? `Powered by Google Gemini${geminiModel ? ` (${geminiModel})` : ''}, called from TravelMate's server.` : 'Running the built-in offline planner.'}</p>
        </div>
        {!geminiConfigured && <Alert tone="warning" title="Gemini not configured">Answers come from TravelMate's offline planner using its own destination data. Set GEMINI_API_KEY on the backend for full AI answers.</Alert>}
        <label className="field">
          <span className="field-label">Trip context</span>
          <select className="input select" value={tripId} onChange={(e) => { setTripId(e.target.value); setActive(null); }}>
            <option value="">No trip - general questions</option>
            {trips.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
          </select>
          <span className="field-hint">Shares the trip's destination, dates, budget, travellers and itinerary - only for trips you can view.</span>
        </label>
        <div>
          <div className="field-label mb-1">Past conversations</div>
          <div className="conv-list">
            {conversations.map((c) => (
              <div key={c.id} className={`conv-item ${active === c.id ? 'active' : ''}`} onClick={() => { setActive(c.id); setTripId(c.tripId ? String(c.tripId) : ''); }} role="button" tabIndex={0}
                onKeyDown={(e) => { if (e.key === 'Enter') { setActive(c.id); setTripId(c.tripId ? String(c.tripId) : ''); } }}>
                <MessageSquare size={14} />
                <span className="grow conv-title">{c.title}</span>
                <span className="xs faint nowrap">{relative(c.updatedAt)}</span>
                <button className="btn btn-ghost btn-sm" onClick={(e) => { e.stopPropagation(); remove(c.id); }} aria-label="Delete conversation"><Trash2 size={12} /></button>
              </div>
            ))}
            {!conversations.length && <span className="xs faint">No conversations yet.</span>}
          </div>
        </div>
        <p className="xs faint row"><ShieldCheck size={14} /> The Gemini key never reaches your browser.</p>
      </aside>
      <section className="concierge-chat">
        <ChatPanel key={`${active}-${tripId}`} conversationId={active} tripId={tripId ? Number(tripId) : undefined} initialPrompt={active ? undefined : initial}
          onConversationChange={(id) => { setActive(id); load(); }} />
      </section>
    </div>
  );
}
