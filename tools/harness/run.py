"""월드젠 검증 하네스. 마인크래프트 없이 생성 로직(순수 함수)만 컴파일해서 돌린다.
사용: python tools/harness/run.py Phase1   (테스트 클래스 이름, 여러 개 가능)
"""
import os, shutil, subprocess, sys, tempfile
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.dirname(os.path.dirname(here))
src = os.path.join(root, "src/main/java/com/example/tiercity")
SHARED = ["CityLayout", "DistrictLayout", "FacilityLayout", "Fixtures", "Landmarks", "StartComplex", "TemplateSites", "TierCityConfig"]
build = os.path.join(here, "build"); shutil.rmtree(build, ignore_errors=True)
pkg = os.path.join(build, "src/com/example/tiercity"); os.makedirs(pkg)
shutil.copytree(os.path.join(here, "stubs/net"), os.path.join(build, "src/net"))
for n in SHARED: shutil.copy(os.path.join(src, n + ".java"), pkg)
for f in os.listdir(os.path.join(here, "tests/com/example/tiercity")):
    shutil.copy(os.path.join(here, "tests/com/example/tiercity", f), pkg)
files = [os.path.join(d, f) for d, _, fs in os.walk(os.path.join(build, "src")) for f in fs if f.endswith(".java")]
out = os.path.join(build, "out")
subprocess.check_call(["javac", "-nowarn", "-encoding", "UTF-8", "-source", "17", "-target", "17", "-d", out] + files)
for t in sys.argv[1:] or ["Phase1"]:
    name, _, args = t.partition(":")          # 이름:인자1,인자2 로 인자 전달
    subprocess.call(["java", "-Xmx6g", "-Dstdout.encoding=UTF-8", "-cp", out, "com.example.tiercity." + name] + (args.split(",") if args else []))
