import { useState } from 'react';
import { Upload, FileCheck2 } from 'lucide-react';
import { adminApi } from '../../api';
import { useToast } from '../../context/ToastContext';
import { Alert, Button } from '../../components/ui/primitives';

const ENTITIES = {
  destinations: {
    label: 'Destinations',
    columns: 'name, state_code (or state), district, nearest_town, category, latitude, longitude, best_season, recommended_duration_days, estimated_daily_budget, popularity, tags (a;b), attractions (a;b), wikipedia_title, description, official_website, opening_hours, entry_fee, main_image_url, source_name, source_url',
    sample: 'name,state_code,district,category,latitude,longitude,best_season,estimated_daily_budget,tags,attractions\nKolleru Lake,AP,Eluru,Lake,16.65,81.20,Nov–Feb,1800,birds;lake,Kolleru Bird Sanctuary\n',
  },
  attractions: {
    label: 'Attractions',
    columns: 'destination_slug (or destination + state_code), name, category (SIGHTSEEING, HERITAGE, TEMPLES, …), latitude, longitude, description, opening_hours, entry_fee, official_website, source_name',
    sample: 'destination_slug,name,category\nhyderabad,Birla Mandir,TEMPLES\n',
  },
  hotels: {
    label: 'Stays',
    columns: 'destination_slug (or destination + state_code), name, property_type (HOTEL, RESORT, HERITAGE, HOMESTAY, HOSTEL, GUEST_HOUSE), price_tier (BUDGET, MID_RANGE, PREMIUM, LUXURY), area, address, latitude, longitude, website, amenities (a;b), est_price_min, est_price_max, description',
    sample: 'destination_slug,name,property_type,price_tier,area\nmunnar,Example Tea Estate Bungalow,HOMESTAY,MID_RANGE,Chithirapuram\n',
  },
};

/** Bulk import of catalogue data from CSV or JSON with a dry-run preview. */
export default function AdminImport() {
  const toast = useToast();
  const [entity, setEntity] = useState('destinations');
  const [file, setFile] = useState(null);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);
  const cfg = ENTITIES[entity];

  const run = async (dryRun) => {
    if (!file) { toast.info('Choose a CSV or JSON file first'); return; }
    setBusy(true);
    try {
      const r = await adminApi.importFile(entity, file, dryRun);
      setResult({ ...r, dryRun });
      toast[r.skipped ? 'warning' : 'success'](`${dryRun ? 'Dry run: ' : ''}${r.created} new, ${r.updated} updated, ${r.skipped} skipped`);
    } catch (e) { toast.error(e); } finally { setBusy(false); }
  };

  const downloadSample = () => {
    const blob = new Blob([cfg.sample], { type: 'text/csv' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `${entity}-sample.csv`;
    a.click();
    URL.revokeObjectURL(a.href);
  };

  return (
    <div className="grid grid-main-side">
      <div className="card stack">
        <div className="segmented">
          {Object.entries(ENTITIES).map(([k, v]) => <button key={k} className={entity === k ? 'active' : ''} onClick={() => { setEntity(k); setResult(null); }}>{v.label}</button>)}
        </div>
        <label className="dropzone">
          <Upload size={26} />
          <strong>{file ? file.name : 'Choose a .csv or .json file'}</strong>
          <span className="xs faint">Up to 5 MB · 5,000 rows · UTF-8</span>
          <input type="file" accept=".csv,.json,text/csv,application/json" onChange={(e) => { setFile(e.target.files?.[0] || null); setResult(null); }} />
        </label>
        <div className="row-wrap">
          <Button icon={FileCheck2} loading={busy} onClick={() => run(true)}>Validate (dry run)</Button>
          <Button variant="primary" icon={Upload} loading={busy} onClick={() => run(false)}>Import</Button>
          <Button variant="ghost" onClick={downloadSample}>Download sample CSV</Button>
        </div>
        {result && (
          <div className="stack-sm">
            <Alert tone={result.skipped ? 'warning' : 'success'} title={result.dryRun ? 'Dry run - nothing was saved' : 'Import finished'}>
              {result.created} new · {result.updated} updated · {result.skipped} skipped
            </Alert>
            {result.errors.length > 0 && (
              <div className="table-wrap"><table className="table"><thead><tr><th>Row</th><th>Problem</th></tr></thead>
                <tbody>{result.errors.map((e) => <tr key={e.row}><td>{e.row}</td><td>{e.message}</td></tr>)}</tbody></table></div>
            )}
          </div>
        )}
      </div>
      <div className="card card-soft stack-sm">
        <h3>Columns</h3>
        <p className="small muted">{cfg.columns}</p>
        <h4>Rules</h4>
        <ul className="small muted" style={{ paddingLeft: 18, margin: 0 }}>
          <li>Rows are upserted: an existing place with the same name in the same state (or destination) is updated.</li>
          <li>Invalid rows are skipped and listed; valid rows are still imported.</li>
          <li>Only add real places. Leave hours, fees and websites empty unless you have verified them.</li>
          <li>JSON files must be an array of objects using the same keys; lists may be arrays.</li>
          <li>The full India dataset lives in <code>database/seed/*.csv</code> - re-importing it is safe.</li>
        </ul>
      </div>
    </div>
  );
}
