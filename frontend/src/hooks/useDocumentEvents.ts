import { useEffect } from 'react';
import { eventsUrl, type StatusEvent } from '../api';

export function useDocumentEvents(onEvent: (event: StatusEvent) => void) {
  useEffect(() => {
    const source = new EventSource(eventsUrl());

    const handler = (message: MessageEvent) => {
      try {
        const data = JSON.parse(message.data) as StatusEvent;
        onEvent(data);
      } catch {
        // ignore malformed payloads
      }
    };

    source.addEventListener('document.status', handler as EventListener);
    source.onerror = () => {
      // EventSource reconnects automatically
    };

    return () => {
      source.removeEventListener('document.status', handler as EventListener);
      source.close();
    };
  }, [onEvent]);
}
