# gauguin-hyperos4-port

Cloud-assisted **HyperOS 4** porting repository for **Redmi Note 9 Pro 5G (`gauguin`)** using **Redmi K70 (`vermeer`)** Stable as donor ROM, designed for seamless **PC ↔ Tablet (Termux)** AI Agent collaboration.

## Directory Layout
```text
├── AGENTS.md                         # Shared rules for PC & Tablet Agents
├── HANDOVER.md                       # Live progress & handover log
├── config/
│   ├── device.env                    # Target & donor device parameters
│   └── debloat.list                  # 6GB RAM debloat list
├── overlays/
│   ├── device_features/              # gauguin.xml feature overrides
│   ├── prop/custom.prop              # System/product prop overrides
│   └── sepolicy/extra_sepolicy.cil   # Extra SELinux rules (micharge, etc.)
├── scripts/
│   ├── unpack_rom.sh                 # Unpack payload.bin / super / EROFS
│   ├── port_vermeer_to_gauguin.sh    # Merge base vendor + donor system & patch
│   └── pack_rom.sh                   # Repack EROFS, super, split 1900m 7z volumes
└── .github/workflows/
    └── port_hyperos4.yml             # Cloud build & Release workflow
```

## Tablet Termux One-Time Setup
```bash
pkg update && pkg install -y git gh
gh auth login
git clone https://github.com/RustleMaples/gauguin-hyperos4-port.git
cd gauguin-hyperos4-port
```

## Daily Sync Workflow
- Start work: `git pull --rebase` (then have your Agent read `AGENTS.md` and `HANDOVER.md`)
- End work: update `HANDOVER.md`, then `git add <files> && git commit -m "..." && git push`
