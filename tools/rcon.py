import os, socket, struct, sys

HOST='127.0.0.1'; PORT=25576; PASSWORD=os.environ.get('TCAT_RCON_PASSWORD')

def packet(req_id, kind, body):
    data=body.encode('utf-8')
    payload = struct.pack('<ii', req_id, kind) + data + b'\x00\x00'
    return struct.pack('<i', len(payload)) + payload

def recv_packet(sock):
    raw=sock.recv(4)
    if len(raw)<4: return None
    length=struct.unpack('<i', raw)[0]
    data=b''
    while len(data)<length:
        chunk=sock.recv(length-len(data))
        if not chunk: break
        data+=chunk
    req_id, kind=struct.unpack('<ii', data[:8])
    return req_id, kind, data[8:-2].decode('utf-8', errors='replace')

def main():
    if not PASSWORD:
        raise SystemExit('Set TCAT_RCON_PASSWORD to the development server RCON password.')
    if len(sys.argv) > 1 and sys.argv[1] == '--stdin':
        cmd = sys.stdin.read().rstrip('\r\n')
    else:
        cmd = ' '.join(sys.argv[1:])
    with socket.create_connection((HOST, PORT), timeout=10) as s:
        s.sendall(packet(7,3,PASSWORD)); recv_packet(s)
        s.sendall(packet(8,2,cmd)); result = recv_packet(s)
        print(result[2] if result else '')

if __name__=='__main__': main()