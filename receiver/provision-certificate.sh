#!/usr/bin/env bash
# Run on the owner's Mac, not on public CI. Output contains one server private key container.
set -euo pipefail
umask 077
if [[ $# != 2 ]]; then echo 'Usage: provision-certificate.sh PRIVATE_TV_IPV4 NEW_OUTPUT_DIRECTORY' >&2; exit 1; fi
IP="$1"; OUT="$2"
python3 - "$IP" <<'PY'
import ipaddress,sys
x=ipaddress.IPv4Address(sys.argv[1]); nets=[ipaddress.ip_network(n) for n in ('10.0.0.0/8','172.16.0.0/12','192.168.0.0/16')]
if not any(x in n for n in nets):raise SystemExit('Only RFC1918 private IPv4 accepted')
PY
mkdir "$OUT"; tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/ca.cnf" <<CFG
[req]
prompt = no
distinguished_name = dn
x509_extensions = ca_ext
[dn]
CN = TV Gia Dinh Local CA
[ca_ext]
basicConstraints = critical,CA:true,pathlen:0
keyUsage = critical,keyCertSign,cRLSign
subjectKeyIdentifier = hash
nameConstraints = critical,permitted;IP:$IP/255.255.255.255
CFG
openssl req -new -x509 -newkey rsa:2048 -nodes -sha256 -days 365 -keyout "$tmp/root.key" -out "$OUT/root-ca.pem" -config "$tmp/ca.cnf" >/dev/null 2>&1
openssl req -new -newkey rsa:2048 -nodes -sha256 -subj "/CN=TV Gia Dinh Receiver" -keyout "$tmp/receiver.key" -out "$tmp/receiver.csr" >/dev/null 2>&1
cat > "$tmp/leaf.ext" <<CFG
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
subjectAltName=IP:$IP
subjectKeyIdentifier=hash
authorityKeyIdentifier=keyid,issuer
CFG
openssl x509 -req -in "$tmp/receiver.csr" -CA "$OUT/root-ca.pem" -CAkey "$tmp/root.key" -CAserial "$tmp/ca.srl" -CAcreateserial -out "$OUT/receiver-cert.pem" -days 364 -sha256 -extfile "$tmp/leaf.ext" >/dev/null 2>&1
openssl verify -CAfile "$OUT/root-ca.pem" -verify_ip "$IP" "$OUT/receiver-cert.pem"
openssl pkcs12 -export -inkey "$tmp/receiver.key" -in "$OUT/receiver-cert.pem" -certfile "$OUT/root-ca.pem" -name family-receiver -out "$OUT/receiver.p12" -passout pass:family-local -keypbe PBE-SHA1-3DES -certpbe PBE-SHA1-3DES -macalg sha1 >/dev/null 2>&1
openssl x509 -in "$OUT/root-ca.pem" -outform DER -out "$OUT/TV-Gia-Dinh-CA.cer"
python3 - "$OUT" <<'PY'
import plistlib,uuid,pathlib,sys
p=pathlib.Path(sys.argv[1]); cert=(p/'TV-Gia-Dinh-CA.cer').read_bytes()
conf={'PayloadType':'Configuration','PayloadVersion':1,'PayloadIdentifier':'vn.familytv.remote.ca','PayloadUUID':str(uuid.uuid4()),'PayloadDisplayName':'TV Gia đình — chứng chỉ mạng nội bộ','PayloadDescription':'Chứng chỉ CA riêng cho đúng TV trong mạng gia đình. Gỡ hồ sơ khi ngừng sử dụng.','PayloadRemovalDisallowed':False,'PayloadContent':[{'PayloadType':'com.apple.security.root','PayloadVersion':1,'PayloadIdentifier':'vn.familytv.remote.ca.cert','PayloadUUID':str(uuid.uuid4()),'PayloadDisplayName':'TV Gia đình Local CA','PayloadCertificateFileName':'TV-Gia-Dinh-CA.cer','PayloadContent':cert}]}
(p/'TV-Gia-Dinh-CA.mobileconfig').write_bytes(plistlib.dumps(conf))
PY
openssl x509 -in "$OUT/root-ca.pem" -noout -fingerprint -sha256 > "$OUT/fingerprint.txt"
echo 'Certificate ready. Root signing key was kept in a temporary folder and is removed. The receiver.p12 contains a private key; never upload it or send it to phones.'
