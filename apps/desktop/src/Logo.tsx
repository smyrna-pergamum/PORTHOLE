/** Animated PORTHOLE mark: brass porthole, sweeping radar, pulsing blip. */
const RIVETS = Array.from({ length: 8 }, (_, i) => {
  const a = ((22.5 + 45 * i) * Math.PI) / 180;
  return { x: 54 + 26.7 * Math.cos(a), y: 54 + 26.7 * Math.sin(a) };
});

export default function Logo({ live, size = 44 }: { live: boolean; size?: number }) {
  return (
    <svg className={`logo ${live ? "logo-live" : ""}`} width={size} height={size} viewBox="18 18 72 72" aria-hidden>
      <defs>
        <linearGradient id="lg-sea" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#3B0F8C" />
          <stop offset="0.5" stopColor="#1D4ED8" />
          <stop offset="1" stopColor="#0D9488" />
        </linearGradient>
        <linearGradient id="lg-brass" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#FEF3C7" />
          <stop offset="0.35" stopColor="#FCD34D" />
          <stop offset="0.7" stopColor="#F59E0B" />
          <stop offset="1" stopColor="#9A3412" />
        </linearGradient>
        <radialGradient id="lg-water" cx="0.45" cy="0.42" r="0.65">
          <stop offset="0" stopColor="#0E4F7A" />
          <stop offset="0.6" stopColor="#061B3A" />
          <stop offset="1" stopColor="#020617" />
        </radialGradient>
        <linearGradient id="lg-sweep" x1="1" y1="0" x2="0" y2="0.6">
          <stop offset="0" stopColor="#2DD4BF" stopOpacity="0.85" />
          <stop offset="1" stopColor="#2DD4BF" stopOpacity="0" />
        </linearGradient>
      </defs>
      <circle cx="54" cy="54" r="35.5" fill="url(#lg-sea)" />
      <circle cx="54" cy="54" r="26.7" fill="none" stroke="url(#lg-brass)" strokeWidth="6.6" />
      {RIVETS.map((r, i) => (
        <circle key={i} cx={r.x} cy={r.y} r="1.35" fill="#FFFBEB" />
      ))}
      <circle cx="54" cy="54" r="23.4" fill="url(#lg-water)" />
      <g stroke="#5EEAD4" strokeOpacity="0.28" strokeWidth="0.3" fill="none">
        <circle cx="54" cy="54" r="8" />
        <circle cx="54" cy="54" r="15.7" />
      </g>
      <g className="logo-sweep">
        <path d="M54 54 L35.3 39.9 A23.4 23.4 0 0 1 69.7 36.6 Z" fill="url(#lg-sweep)" />
        <path d="M54 54 L69.7 36.6" stroke="#CCFBF1" strokeWidth="0.7" strokeLinecap="round" />
      </g>
      <g className="logo-blip">
        <circle cx="60.4" cy="41" r="4.5" fill="#FB7185" opacity="0.35" />
        <circle cx="60.4" cy="41" r="1.5" fill="#FFE4E6" stroke="#FB7185" strokeWidth="0.6" />
      </g>
      <circle cx="54" cy="54" r="2" fill="#ECFEFF" />
    </svg>
  );
}
