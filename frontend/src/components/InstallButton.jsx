import { useEffect, useState } from 'react';

function isInstalled() {
  // navigator.standalone is the older, iOS-only way to ask the same question.
  return window.matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
}

function isIosSafari() {
  const { userAgent, platform, maxTouchPoints } = navigator;
  // An iPad reports itself as a Mac, but no Mac has a touch screen.
  const isIos = /iPhone|iPad|iPod/.test(userAgent) || (platform === 'MacIntel' && maxTouchPoints > 1);
  const isOtherBrowser = /CriOS|FxiOS|EdgiOS|OPiOS/.test(userAgent);
  return isIos && !isOtherBrowser;
}

export default function InstallButton() {
  const [installed, setInstalled] = useState(isInstalled);
  const [installEvent, setInstallEvent] = useState(null);
  const [showSteps, setShowSteps] = useState(false);

  useEffect(() => {
    function keepEvent(event) {
      // Stops the browser's own prompt, so installing starts from our button.
      event.preventDefault();
      setInstallEvent(event);
    }
    function markInstalled() {
      setInstalled(true);
    }
    window.addEventListener('beforeinstallprompt', keepEvent);
    window.addEventListener('appinstalled', markInstalled);
    return () => {
      window.removeEventListener('beforeinstallprompt', keepEvent);
      window.removeEventListener('appinstalled', markInstalled);
    };
  }, []);

  function install() {
    installEvent.prompt();
    // The browser allows each event to be used once. It sends a new one if installing is still possible.
    setInstallEvent(null);
  }

  if (installed) return null;

  if (installEvent) {
    return <button type="button" className="button button--header" onClick={install}>Install app</button>;
  }

  // Safari on iOS has no install event, so the best we can do is explain the steps.
  if (isIosSafari()) {
    return (
      <div className="install">
        <button
          type="button"
          className="button button--header"
          aria-expanded={showSteps}
          aria-controls="install-steps"
          onClick={() => setShowSteps(!showSteps)}
        >
          Install app
        </button>
        <p id="install-steps" className="install__steps" hidden={!showSteps}>
          Tap Share, then Add to Home Screen.
        </p>
      </div>
    );
  }

  return null;
}
