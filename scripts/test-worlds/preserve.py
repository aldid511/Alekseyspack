"""Sets preserve = true on every index.toml entry under a folder (except datapacks/ and
serverconfig/triage-server.toml, which must update), so
packwiz-installer installs those files once and then leaves them alone."""
import re, sys
index, prefix = sys.argv[1], sys.argv[2]
text = open(index).read()
blocks = text.split("\n[[files]]\n")
out = [blocks[0]]
for b in blocks[1:]:
    m = re.search(r'^file = "(.*)"$', b, re.M)
    if (m and m.group(1).startswith(prefix) and "/datapacks/" not in m.group(1)
            and not m.group(1).endswith("/serverconfig/triage-server.toml") and "preserve" not in b):
        b = b.rstrip("\n") + "\npreserve = true\n"
    out.append(b)
open(index, "w").write("\n[[files]]\n".join(out))
