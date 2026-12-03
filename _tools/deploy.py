# -*- coding: utf-8 -*-
"""TimeGap 部署/存档工具。

用法:
    python deploy.py                  # 只存档 mods 里当前那份
    python deploy.py --new <jar路径>  # 存档新包 + 部署到 mods
    python deploy.py --list           # 列出已存档版本
"""
import os, sys, shutil, hashlib, time, glob

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODS = r"D:\我的世界启动器\列车4.0\.minecraft\versions\残月4.0\mods"
STORE = os.path.join(ROOT, "_backup", "deployed")
JAR_NAME = "TimeGap-1.0.0.jar"

def md5(p):
    h = hashlib.md5()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()

def archive(path):
    os.makedirs(STORE, exist_ok=True)
    size = os.path.getsize(path)
    ts = time.strftime("%Y%m%d-%H%M%S", time.localtime(os.path.getmtime(path)))
    dst = os.path.join(STORE, "TimeGap-%s-%dB.jar" % (ts, size))
    if os.path.exists(dst):
        print("[=] 已存在，跳过:", os.path.basename(dst))
        return dst
    shutil.copy2(path, dst)
    if md5(path) != md5(dst):
        print("[!] 校验失败:", dst)
        return None
    print("[+] 存档:", os.path.basename(dst))
    return dst

def main():
    args = sys.argv[1:]
    if "--list" in args:
        files = sorted(glob.glob(os.path.join(STORE, "*.jar")))
        for f in files:
            print("%-40s %8dB  %s" % (os.path.basename(f), os.path.getsize(f), md5(f)[:8]))
        print("共 %d 份" % len(files))
        return

    cur = os.path.join(MODS, JAR_NAME)
    if os.path.exists(cur):
        print("[i] mods 当前:", os.path.getsize(cur), "B", md5(cur)[:8])
        archive(cur)
    else:
        print("[!] mods 里没有:", cur)

    if "--new" in args:
        i = args.index("--new")
        if i + 1 >= len(args):
            print("[!] --new 后缺路径")
            return
        new = args[i + 1]
        if not os.path.isfile(new):
            print("[!] 文件不存在:", new)
            return
        print("[i] 新包:", os.path.getsize(new), "B", md5(new)[:8])
        archive(new)
        src_md5 = md5(new)
        shutil.copy2(new, cur)
        if md5(cur) != src_md5:
            print("[!] 部署校验失败")
            return
        print("[+] 已部署:", os.path.getsize(cur), "B", md5(cur)[:8])

if __name__ == "__main__":
    main()
