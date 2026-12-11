# Device Features Overlay

Place the verified `gauguin.xml` (copied from the working `gauguin` HyperOS 4 base ROM's `product/etc/device_features/gauguin.xml`) in this directory.

During `scripts/port_vermeer_to_gauguin.sh`, any `*.xml` files here will be installed to `product/etc/device_features/` and donor `vermeer.xml` will be removed.
