"""게임 안 성능 측정(개발용): python tools/bench/run.py 이름 [JVM 인자...]   (예: run.py zgc -Xmx2G -XX:+UseZGC, Embeddium과 함께: run.py emb -Pembeddium ...)

개발 클라이언트(gradlew runClient -Pbench=이름)를 띄우면 client/Bench가 고정 시드로 새 세계를 만들어 정해진 자리에서
프레임 시간을 재고 run/bench/result.txt에 결과를 덧붙인다. 측정이 끝나면 이 스크립트가 jcmd로 JFR 기록을
run/bench/이름.jfr로 받은 뒤 게임을 끈다. 집계: java tools/bench/JfrTop.java run/bench/이름.jfr [시작ms 끝ms] [스레드 묶음]
"""
import os, pathlib, subprocess, sys, time

root = pathlib.Path(__file__).resolve().parents[2]
label = sys.argv[1]
bench = root / 'run' / 'bench'
bench.mkdir(parents=True, exist_ok=True)
log = bench / f'{label}.log'
jdk = os.environ.get('JDK17', r'C:\Program Files\Java\jdk-17')
jcmd = os.path.join(jdk, 'bin', 'jcmd.exe')
jfr = bench / f'{label}.jfr'

with open(log, 'wb') as f:
    repo = os.environ.get('JFR_REPO', 'D:/tiercity-jfr')                # 공백·한글 없는 경로(JFR 임시 저장소)
    os.makedirs(repo, exist_ok=True)
    cmd = [str(root / 'gradlew.bat'), 'runClient', f'-Pbench={label}', f'-Pjfrrepo={repo}']
    jvm = [a for a in sys.argv[2:] if not a.startswith('-P')]      # -P로 시작하면 gradle 속성(예: -Pembeddium)
    cmd += [a for a in sys.argv[2:] if a.startswith('-P')]
    if jvm:
        cmd.append('-Pbenchjvm=' + ' '.join(jvm))
    p = subprocess.Popen(cmd, cwd=root, stdout=f, stderr=subprocess.STDOUT)
    dumped = False
    while p.poll() is None:
        time.sleep(2)
        if dumped or b'[bench] done' not in log.read_bytes():
            continue
        dumped = True
        pid = None
        for line in subprocess.run([jcmd, '-l'], capture_output=True, text=True, errors='replace').stdout.splitlines():
            if 'bootstraplauncher' in line.lower():
                pid = line.split()[0]
        if pid:
            r = subprocess.run([jcmd, pid, 'JFR.dump', 'name=bench', f'filename=bench/{label}.jfr'], capture_output=True, text=True, errors='replace')
            print(r.stdout.strip()[-300:])
        else:
            print('client pid not found')
        (bench / 'release').write_text('ok')
    print('exit', p.returncode)

text = (bench / 'result.txt').read_text(encoding='utf-8')
print(text[text.rfind(f'== {label} '):])
