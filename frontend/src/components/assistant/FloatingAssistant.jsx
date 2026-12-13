import { useState } from 'react';
import { Sparkles, X } from 'lucide-react';
import ChatPanel from './ChatPanel';

export default function FloatingAssistant() {
  const [open, setOpen] = useState(false);
  const [conv, setConv] = useState(null);
  return (
    <>
      {open && (
        <div className="assistant-panel" role="dialog" aria-label="TravelMate AI assistant">
          <ChatPanel compact conversationId={conv} onConversationChange={setConv} />
        </div>
      )}
      <button className="fab" onClick={() => setOpen(!open)} aria-label={open ? 'Close assistant' : 'Open TravelMate AI'}>
        {open ? <X size={24} /> : <Sparkles size={24} />}
      </button>
    </>
  );
}
