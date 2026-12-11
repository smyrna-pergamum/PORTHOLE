; PORTHOLE installer hooks (Tauri NSIS).
; After the agent is copied, install what the phone needs on the PC side, in one
; UAC prompt: the bundled Virtual Display Driver (the phone as a real second
; screen, Extend) and PORTHOLE Camera (the phone as a webcam, Windows 11).
; The agent does nothing for parts that are already there.
!macro NSIS_HOOK_POSTINSTALL
  DetailPrint "Installing Virtual Display Driver and PORTHOLE Camera..."
  nsExec::ExecToLog '"$INSTDIR\porthole-desktop.exe" --install-devices "$INSTDIR\vdd" "$INSTDIR\vcam\porthole_vcam.dll"'
  Pop $0
  DetailPrint "PORTHOLE devices: exit code $0"
!macroend
