[ -f ../m35-orodja/izpit.pid ] && taskkill //F //PID $(cat ../m35-orodja/izpit.pid) >/dev/null 2>&1
# vse.sh [samo=..] [del=2]: ustavi, nov svet, zazeni, izpit v ozadju -> ../m35-orodja/izpit.txt
bash audit/m31-orodja/do.sh 1 - xx stop >/dev/null 2>&1 & sleep 7; kill $! 2>/dev/null
rm -rf ../m27-streznik/svet-izpit ../m27-streznik/ukazi
(bash audit/m31-orodja/zazeni.sh 60 > /dev/null 2>&1 &); sleep 14
for i in $(seq 70); do grep -qaE "Done \(" ../m27-streznik/tek.log && break; sleep 1; done; grep -aE "Done \(" ../m27-streznik/tek.log | cut -c1-90
(PYTHONUNBUFFERED=1 /c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe -X utf8 audit/m39-orodja/izpit.py $* > ../m35-orodja/izpit.txt 2>&1 &)
