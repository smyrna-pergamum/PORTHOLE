export type Transport = "wifi" | "usb" | "bluetooth";
export type Facing = "front" | "back";

export interface Client {
  id: number;
  addr: string;
  device: string;
  connected_at: number;
  via: Transport;
  streaming: boolean;
  input: boolean;
  camera: Facing | null;
  mic: boolean;
}

export interface Status {
  version: string;
  host: string;
  ip: string | null;
  port: number;
  transport: Transport;
  clients: Client[];
}

export interface Pairing {
  transport: Transport;
  ok: boolean;
  message: string;
  url: string | null;
  qr_svg: string | null;
}

export interface VirtualDisplay {
  name: string;
  active: boolean;
}

export interface DisplaySupport {
  monitors: number;
  virtual_displays: VirtualDisplay[];
}

export interface MicInfo {
  level: number;
  outputs: string[];
  /** "off", "default" or a device number. */
  output: string;
}

export interface WebcamStatus {
  /** Windows 11: virtual cameras exist. */
  supported: boolean;
  /** PORTHOLE Camera is registered for all apps. */
  installed: boolean;
  /** Some app has the camera open right now. */
  in_use: boolean;
}
