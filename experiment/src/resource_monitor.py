"""
Мониторинг потребления CPU и RAM через psutil.
Используется как контекстный менеджер вокруг секций кода.
"""
from __future__ import annotations

import threading
import time

import psutil


class ResourceMonitor:
    """
    Запускает фоновый поток, который каждые `interval` секунд
    снимает снэпшоты CPU% и RSS (MB) текущего процесса.
    """

    def __init__(self, interval: float = 0.5):
        self.interval = interval
        self._proc = psutil.Process()
        self._stop_event = threading.Event()
        self._thread: threading.Thread | None = None
        self.cpu_samples: list[float] = []
        self.rss_samples: list[float] = []

    def start(self) -> "ResourceMonitor":
        self._stop_event.clear()
        self._thread = threading.Thread(target=self._run, daemon=True)
        self._thread.start()
        return self

    def _run(self) -> None:
        while not self._stop_event.is_set():
            try:
                self.cpu_samples.append(self._proc.cpu_percent(interval=None))
                self.rss_samples.append(self._proc.memory_info().rss / 1024 / 1024)
            except psutil.NoSuchProcess:
                break
            time.sleep(self.interval)

    def stop(self) -> dict[str, float]:
        self._stop_event.set()
        if self._thread:
            self._thread.join(timeout=2)
        return self.summary()

    def summary(self) -> dict[str, float]:
        import numpy as np
        if not self.rss_samples:
            return {"cpu_mean_pct": 0.0, "cpu_max_pct": 0.0, "ram_peak_mb": 0.0, "ram_mean_mb": 0.0}
        return {
            "cpu_mean_pct": round(float(np.mean(self.cpu_samples)), 2),
            "cpu_max_pct": round(float(np.max(self.cpu_samples)), 2),
            "ram_peak_mb": round(float(np.max(self.rss_samples)), 1),
            "ram_mean_mb": round(float(np.mean(self.rss_samples)), 1),
        }

    def __enter__(self) -> "ResourceMonitor":
        return self.start()

    def __exit__(self, *_) -> None:
        self.stop()
