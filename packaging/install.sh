#!/bin/sh
# Pasang NyamSiim untuk satu pengguna di Debian, tanpa root.
#
#   packaging/install.sh            -> pasang ke $HOME/.local
#   PREFIX=/opt/nyamsiim packaging/install.sh   (butuh root)
#
# Yang dipasang:
#   $PREFIX/share/nyamsiim/NyamSiim<ver>.jar
#   $PREFIX/bin/nyamsiim
#   $PREFIX/share/applications/nyamsiim.desktop
#   $PREFIX/share/icons/hicolor/128x128/apps/nyamsiim.png
#
# Pastikan $PREFIX/bin ada di PATH dan jalankan build dulu: ant jar

set -eu

REPO_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
PREFIX=${PREFIX:-$HOME/.local}

SHARE="$PREFIX/share/nyamsiim"
BIN="$PREFIX/bin"
APPS="$PREFIX/share/applications"
ICONDIR="$PREFIX/share/icons/hicolor/128x128/apps"

# Cari jar hasil build (varian -bare dan -test dilewati)
JAR=""
for candidate in "$REPO_DIR"/build/jars/NyamSiim*.jar; do
	if [ -f "$candidate" ]; then
		case "$candidate" in
			*-bare.jar|*-test.jar) continue ;;
		esac
		JAR=$candidate
		break
	fi
done

if [ -z "$JAR" ]; then
	echo "install.sh: jar belum ada di $REPO_DIR/build/jars/" >&2
	echo "Jalankan 'ant jar' lebih dulu." >&2
	exit 1
fi

echo "NyamSiim: memasang ke $PREFIX"
echo "  jar     : $JAR"

mkdir -p "$SHARE" "$BIN" "$APPS" "$ICONDIR"

# Hapus jar versi lama agar tidak menumpuk di folder share
for old_jar in "$SHARE"/NyamSiim*.jar; do
	[ -e "$old_jar" ] && rm -f -- "$old_jar"
done

cp "$JAR" "$SHARE/"
cp "$REPO_DIR/nyamsiim" "$BIN/nyamsiim"
chmod +x "$BIN/nyamsiim"
# Tulis path penuh launcher ke .desktop agar tetap jalan meski $BIN tidak ada di PATH sesi grafis
{
	while IFS= read -r line; do
		case "$line" in
			Exec=*) printf 'Exec=%s %%f\n' "$BIN/nyamsiim" ;;
			*) printf '%s\n' "$line" ;;
		esac
	done < "$REPO_DIR/packaging/nyamsiim.desktop"
} > "$APPS/nyamsiim.desktop"
cp "$REPO_DIR/packaging/nyamsiim.png" "$ICONDIR/nyamsiim.png"

# Perbarui cache desktop bila tools-nya ada (opsional)
if command -v update-desktop-database >/dev/null 2>&1; then
	update-desktop-database "$APPS" >/dev/null 2>&1 || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
	gtk-update-icon-cache -q "$PREFIX/share/icons/hicolor" >/dev/null 2>&1 || true
fi

echo "Selesai."
echo
echo "Jalankan dengan: $BIN/nyamsiim"
case ":$PATH:" in
	*":$BIN:"*) ;;
	*) echo "Catatan: $BIN belum ada di PATH." ;;
esac
