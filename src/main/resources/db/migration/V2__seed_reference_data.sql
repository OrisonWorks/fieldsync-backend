-- Demo field agents. The api_key values are demo credentials for the X-Agent-Key header.
INSERT INTO agents (id, name, region, api_key, active) VALUES
  ('AG-001', 'Chanda Mulenga', 'Lusaka',     'demo-key-ag-001', TRUE),
  ('AG-002', 'Mwila Banda',    'Copperbelt', 'demo-key-ag-002', TRUE),
  ('AG-003', 'Natasha Phiri',  'Eastern',    'demo-key-ag-003', TRUE);

INSERT INTO merchants (id, name, district, phone) VALUES
  ('MR-001', 'Kabwata Corner Shop',     'Lusaka',  '+260971000001'),
  ('MR-002', 'Soweto Market Stall 14',  'Lusaka',  '+260971000002'),
  ('MR-003', 'Chisokone Wholesalers',   'Kitwe',   '+260961000003'),
  ('MR-004', 'Nakadoli Grocery',        'Kitwe',   '+260961000004'),
  ('MR-005', 'Chipata Boma Tuck Shop',  'Chipata', '+260951000005');
