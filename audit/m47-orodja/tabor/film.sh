# film.sh <staro|novo> : own client joins the test copy and plays m33/aim2-<name>.txt
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; cd $O; rm -f vik-klient/screenshots/slaves-aim2-$1-*.png
timeout 280 "/c/Program Files/nodejs/node.exe" m32-gradnja/audit/m27-orodja/paket.js klient vik-klient $(cygpath -m $O)/m33/aim2-$1.txt 25897; ls vik-klient/screenshots | grep aim2-$1
