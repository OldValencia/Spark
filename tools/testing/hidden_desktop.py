"""Windows on a desktop of their own: nothing shows on the author's screen and nothing takes the keyboard."""
import ctypes
import subprocess
import time
from ctypes import wintypes as w

NAME = "SparkSetupTrial"
GENERIC_ALL = 0x10000000
BUTTON_CLICK = 0x00F5

user = ctypes.WinDLL("user32", use_last_error=True)
kernel = ctypes.WinDLL("kernel32", use_last_error=True)
user.CreateDesktopW.restype = w.HANDLE
user.CreateDesktopW.argtypes = [w.LPCWSTR, w.LPVOID, w.LPVOID, w.DWORD, w.DWORD, w.LPVOID]
user.SetThreadDesktop.argtypes = [w.HANDLE]
user.PostMessageW.argtypes = [w.HWND, w.UINT, w.WPARAM, w.LPARAM]
kernel.WaitForSingleObject.argtypes = [w.HANDLE, w.DWORD]
EachWindow = ctypes.WINFUNCTYPE(w.BOOL, w.HWND, w.LPARAM)


class Startup(ctypes.Structure):
    _fields_ = [("size", w.DWORD), ("reserved", w.LPWSTR), ("desktop", w.LPWSTR), ("title", w.LPWSTR),
                *((name, w.DWORD) for name in ("x", "y", "width", "height", "columns", "rows", "fill", "flags")),
                ("show", w.WORD), ("more", w.WORD), ("data", w.LPVOID),
                ("stdin", w.HANDLE), ("stdout", w.HANDLE), ("stderr", w.HANDLE)]


class Started(ctypes.Structure):
    _fields_ = [("process", w.HANDLE), ("thread", w.HANDLE), ("process_id", w.DWORD), ("thread_id", w.DWORD)]


def enter():
    """Moves this thread to the desktop; call it before anything else here."""
    desktop = user.CreateDesktopW(NAME, None, None, 0, GENERIC_ALL, None)
    if not desktop or not user.SetThreadDesktop(desktop):
        raise ctypes.WinError(ctypes.get_last_error())


def start(*command):
    startup, started = Startup(), Started()
    startup.size = ctypes.sizeof(startup)
    startup.desktop = f"WinSta0\\{NAME}"
    line = ctypes.create_unicode_buffer(subprocess.list2cmdline([str(part) for part in command]))
    if not kernel.CreateProcessW(None, line, None, None, False, 0, None, None, ctypes.byref(startup), ctypes.byref(started)):
        raise ctypes.WinError(ctypes.get_last_error())
    return started


def ends(started, seconds=20):
    return kernel.WaitForSingleObject(started.process, seconds * 1000) == 0


def end_tree(started):
    """Ends a program and what it has started; does nothing when it is gone."""
    subprocess.run(["taskkill", "/T", "/F", "/PID", str(started.process_id)], capture_output=True)


def text_of(window):
    text = ctypes.create_unicode_buffer(300)
    user.GetWindowTextW(window, text, 300)
    return text.value


def windows(title):
    found = []

    def visit(window, _):
        if user.IsWindowVisible(window) and text_of(window) == title:
            found.append(window)
        return True

    user.EnumWindows(EachWindow(visit), 0)
    return found


def press(title, button, seconds=20):
    """Presses a button in the window with this title as soon as it is there."""
    until = time.time() + seconds
    while time.time() < until:
        for window in windows(title):
            buttons = []

            def visit(child, _):
                if user.IsWindowVisible(child) and text_of(child) == button:
                    buttons.append(child)
                return True

            user.EnumChildWindows(window, EachWindow(visit), 0)
            if buttons:
                user.PostMessageW(buttons[0], BUTTON_CLICK, 0, 0)
                return True
        time.sleep(0.1)
    return False
