import { Client, type IMessage } from '@stomp/stompjs';
import { API_BASE_URL } from '../utils/constants';

/** http://localhost:8080 -> ws://localhost:8080/ws (https -> wss). */
const WS_URL = `${API_BASE_URL.replace(/^http/, 'ws')}/ws`;

/**
 * Opens a STOMP connection and subscribes to one of the user's private queues. The server knows who
 * the user is from the handshake (the dev-user cookie for now), so no id is sent here.
 * Returns a function that closes the connection.
 */
export function subscribeToUserQueue(
  queue: string,
  onMessage: (body: unknown) => void,
  onConnectionChange: (connected: boolean) => void,
): () => void {
  const client = new Client({
    brokerURL: WS_URL,
    reconnectDelay: 3000,
    onConnect: () => {
      onConnectionChange(true);
      client.subscribe(`/user${queue}`, (msg: IMessage) => onMessage(JSON.parse(msg.body)));
    },
    onWebSocketClose: () => onConnectionChange(false),
    onStompError: () => onConnectionChange(false),
  });
  client.activate();
  return () => {
    void client.deactivate();
  };
}
