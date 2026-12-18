#!/bin/sh
# Makes the offline .html files (the whole game in one file).
# The Aero Launcher goes inside too, when Python 3 is here to put it in the template.
TEMPLATE="javascript/OfflineDownloadTemplate.txt"
if python3 tools/site_build.py --offline-template javascript/OfflineDownloadTemplate.aero.txt; then
	TEMPLATE="javascript/OfflineDownloadTemplate.aero.txt"
else
	echo "Couldn't add the Aero Launcher (needs Python 3); making the offline file without it."
fi
java -cp "desktopRuntime/MakeOfflineDownload.jar:desktopRuntime/CompileEPK.jar" net.lax1dude.eaglercraft.v1_8.buildtools.workspace.MakeOfflineDownload "$TEMPLATE" "javascript/classes.js" "javascript/assets.epk" "javascript/Aero_Client_1.12_Offline_en_US.html" "javascript/Aero_Client_1.12_Offline_International.html" "javascript/lang"
