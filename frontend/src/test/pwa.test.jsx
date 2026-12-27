import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { listTickets } from '../api/tickets.js';
import InstallButton from '../components/InstallButton.jsx';
import OfflineBanner from '../components/OfflineBanner.jsx';
import { mockApi, pageOf } from './helpers.jsx';

const IPHONE_SAFARI =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1';

function sendInstallEvent() {
  const event = new Event('beforeinstallprompt', { cancelable: true });
  event.prompt = vi.fn();
  act(() => window.dispatchEvent(event));
  return event;
}

test('offline banner appears without a connection and leaves when it is back', () => {
  render(<OfflineBanner />);
  expect(screen.queryByText('You are offline.')).not.toBeInTheDocument();

  act(() => window.dispatchEvent(new Event('offline')));
  expect(screen.getByRole('status')).toHaveTextContent('You are offline. Ticket data needs a connection.');

  act(() => window.dispatchEvent(new Event('online')));
  expect(screen.getByRole('status')).toBeEmptyDOMElement();
});

test('offline banner follows whether the server answers', async () => {
  let serverIsDown = true;
  mockApi(() => (serverIsDown ? new Response('', { status: 502 }) : pageOf([])));
  render(<OfflineBanner />);

  await act(() => listTickets({}).catch(() => {}));
  expect(screen.getByText('The ticket server cannot be reached.')).toBeInTheDocument();

  serverIsDown = false;
  await act(() => listTickets({}));
  expect(screen.queryByText('The ticket server cannot be reached.')).not.toBeInTheDocument();
});

test('install button opens the browser prompt once', async () => {
  render(<InstallButton />);
  expect(screen.queryByRole('button')).not.toBeInTheDocument();

  const event = sendInstallEvent();
  await userEvent.click(screen.getByRole('button', { name: 'Install app' }));

  expect(event.defaultPrevented).toBe(true);
  expect(event.prompt).toHaveBeenCalledOnce();
  expect(screen.queryByRole('button')).not.toBeInTheDocument();
});

test('install button explains the steps in Safari on iOS', async () => {
  vi.spyOn(navigator, 'userAgent', 'get').mockReturnValue(IPHONE_SAFARI);
  render(<InstallButton />);

  const steps = screen.getByText('Tap Share, then Add to Home Screen.');
  expect(steps).not.toBeVisible();
  await userEvent.click(screen.getByRole('button', { name: 'Install app' }));
  expect(steps).toBeVisible();
});

test('install button is hidden inside the installed app', () => {
  vi.spyOn(window, 'matchMedia').mockReturnValue({ matches: true });
  render(<InstallButton />);
  sendInstallEvent();
  expect(screen.queryByRole('button')).not.toBeInTheDocument();
});
