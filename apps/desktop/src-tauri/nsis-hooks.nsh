; PORTHOLE installer hooks (Tauri NSIS).
; After the agent is copied, install the bundled Virtual Display Driver so the
; phone can be a real second screen (Extend). The agent asks for UAC itself and
; does nothing if the driver is already there.
!macro NSIS_HOOK_POSTINSTALL
  DetailPrint "Installing Virtual Display Driver..."
  nsExec::ExecToLog '"$INSTDIR\porthole-desktop.exe" --install-vdd "$INSTDIR\vdd"'
  Pop $0
  DetailPrint "Virtual Display Driver: exit code $0"
!macroend
