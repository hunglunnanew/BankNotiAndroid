"""Example backend integration, sandbox only; does not fulfil orders."""
import getpass, secrets, sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'sdk'))
from lunna import Client
c=Client(getpass.getpass('Sandbox key: '))
o=c.create('DEMO-'+secrets.token_hex(4),50000)
print('Open http://127.0.0.1:8766'+o['checkoutPath'])
print(c.get(o['id'])['status'])
