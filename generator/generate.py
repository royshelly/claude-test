#!/usr/bin/env python3
"""
Microservice Generator
Reads a schema.yaml and generates a fully production-ready microservice
for the requested language (node | python | go), then writes the output
to a directory and produces a Helm values override file.

Usage:
  python generate.py --schema schema.yaml --language node --output ./output
"""

import os
import re
import sys
import shutil
import click
import yaml
import inflect
from pathlib import Path
from jinja2 import Environment, FileSystemLoader, StrictUndefined

engine = inflect.engine()

# ── Naming helpers ────────────────────────────────────────────────────────────

def to_snake(s: str) -> str:
    s = re.sub(r'[-\s]+', '_', s)
    s = re.sub(r'([A-Z]+)([A-Z][a-z])', r'\1_\2', s)
    s = re.sub(r'([a-z\d])([A-Z])', r'\1_\2', s)
    return s.lower()

def to_camel(s: str) -> str:
    parts = re.split(r'[-_\s]+', s)
    return parts[0].lower() + ''.join(p.capitalize() for p in parts[1:])

def to_pascal(s: str) -> str:
    return ''.join(p.capitalize() for p in re.split(r'[-_\s]+', s))

def to_kebab(s: str) -> str:
    s = re.sub(r'([A-Z]+)([A-Z][a-z])', r'\1-\2', s)
    s = re.sub(r'([a-z\d])([A-Z])', r'\1-\2', s)
    return re.sub(r'[\s_]+', '-', s).lower()

def singularize(word: str) -> str:
    singular = engine.singular_noun(word)
    return singular if singular else word

def pluralize(word: str) -> str:
    plural = engine.plural_noun(word)
    return plural if plural else word + 's'

# ── Type mapping ──────────────────────────────────────────────────────────────

TYPE_MAP = {
    'node': {
        'string':  'String',
        'number':  'Number',
        'integer': 'Number',
        'boolean': 'Boolean',
        'date':    'Date',
    },
    'python': {
        'string':  'str',
        'number':  'float',
        'integer': 'int',
        'boolean': 'bool',
        'date':    'datetime',
    },
    'go': {
        'string':  'string',
        'number':  'float64',
        'integer': 'int64',
        'boolean': 'bool',
        'date':    'time.Time',
    },
}

JOI_TYPE_MAP = {
    'string':  'Joi.string()',
    'number':  'Joi.number()',
    'integer': 'Joi.number().integer()',
    'boolean': 'Joi.boolean()',
    'date':    'Joi.date().iso()',
}

PYDANTIC_TYPE_MAP = {
    'string':  'str',
    'number':  'float',
    'integer': 'int',
    'boolean': 'bool',
    'date':    'datetime',
}

BSON_TYPE_MAP = {
    'string':  'bsontype.String',
    'number':  'bsontype.Double',
    'integer': 'bsontype.Int64',
    'boolean': 'bsontype.Boolean',
    'date':    'bsontype.DateTime',
}

# ── Context builder ───────────────────────────────────────────────────────────

def build_context(schema: dict, language: str) -> dict:
    svc      = schema['service']
    db       = schema['database']
    api      = schema['api']
    raw_name = svc['name']
    resource_plural   = api['resource']                   # e.g. "products"
    resource_singular = singularize(resource_plural)      # e.g. "product"

    type_map = TYPE_MAP[language]

    fields = []
    for f in schema.get('fields', []):
        ftype = f['type']
        field = {
            **f,
            'lang_type':    type_map.get(ftype, 'string'),
            'joi_type':     JOI_TYPE_MAP.get(ftype, 'Joi.string()'),
            'pydantic_type': PYDANTIC_TYPE_MAP.get(ftype, 'str'),
            'go_bson_type': BSON_TYPE_MAP.get(ftype, 'bsontype.String'),
            'is_string':    ftype == 'string',
            'is_number':    ftype in ('number', 'integer'),
            'is_boolean':   ftype == 'boolean',
            'is_date':      ftype == 'date',
            'has_enum':     bool(f.get('enum')),
            'has_default':  'default' in f,
            'has_min':      'min' in f,
            'has_max':      'max' in f or 'maxLength' in f,
            'min_val':      f.get('min', f.get('minLength', 0)),
            'max_val':      f.get('max', f.get('maxLength', 255)),
            'name_pascal':  to_pascal(f['name']),
            'name_snake':   to_snake(f['name']),
            'name_camel':   to_camel(f['name']),
        }
        fields.append(field)

    port = svc.get('port', 3000)
    if language == 'python':
        port = svc.get('port', 8000)
    elif language == 'go':
        port = svc.get('port', 8080)

    return {
        'service': {
            'name':        raw_name,
            'name_snake':  to_snake(raw_name),
            'name_camel':  to_camel(raw_name),
            'name_pascal': to_pascal(raw_name),
            'name_kebab':  to_kebab(raw_name),
            'description': svc.get('description', ''),
            'version':     svc.get('version', '1.0.0'),
            'port':        port,
        },
        'database': {
            'name':       db['name'],
            'collection': db['collection'],
        },
        'api': {
            'base_path': api.get('basePath', '/api/v1'),
            'resource':  resource_plural,
        },
        'resource': {
            'singular':       resource_singular,
            'plural':         resource_plural,
            'singular_pascal': to_pascal(resource_singular),
            'plural_pascal':   to_pascal(resource_plural),
            'singular_snake':  to_snake(resource_singular),
            'plural_snake':    to_snake(resource_plural),
            'singular_camel':  to_camel(resource_singular),
            'plural_camel':    to_camel(resource_plural),
        },
        'fields':   fields,
        'language': language,
        'has_enum_fields':    any(f.get('has_enum') for f in fields),
        'has_date_fields':    any(f['type'] == 'date' for f in fields),
        'required_fields':    [f for f in fields if f.get('required')],
        'optional_fields':    [f for f in fields if not f.get('required')],
    }

# ── File rendering ────────────────────────────────────────────────────────────

def render_templates(language: str, context: dict, output_dir: Path, template_root: Path):
    lang_dir = template_root / language
    if not lang_dir.exists():
        click.echo(f"[ERROR] No templates found for language '{language}' at {lang_dir}", err=True)
        sys.exit(1)

    env = Environment(
        loader=FileSystemLoader(str(lang_dir)),
        undefined=StrictUndefined,
        keep_trailing_newline=True,
        trim_blocks=True,
        lstrip_blocks=True,
    )

    resource_singular = context['resource']['singular']
    resource_plural   = context['resource']['plural']

    for tmpl_path in sorted(lang_dir.rglob('*.j2')):
        rel = tmpl_path.relative_to(lang_dir)
        # Replace placeholder filename segments with actual resource names
        out_rel = str(rel).replace('resource_singular', resource_singular) \
                          .replace('resource_plural', resource_plural) \
                          .replace('.j2', '')
        out_path = output_dir / out_rel
        out_path.parent.mkdir(parents=True, exist_ok=True)

        tmpl = env.get_template(str(rel.as_posix()))
        out_path.write_text(tmpl.render(**context))
        click.echo(f"  [GEN] {out_path.relative_to(output_dir)}")

def render_helm_values(context: dict, output_dir: Path, helm_root: Path):
    """Generate a service-specific Helm values override from a template."""
    values_tmpl = helm_root / 'values.yaml.j2'
    if not values_tmpl.exists():
        return

    env = Environment(
        loader=FileSystemLoader(str(helm_root)),
        undefined=StrictUndefined,
        keep_trailing_newline=True,
    )
    tmpl = env.get_template('values.yaml.j2')
    out = output_dir / 'helm' / 'values.yaml'
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(tmpl.render(**context))
    click.echo(f"  [GEN] helm/values.yaml")

# ── CLI entry point ───────────────────────────────────────────────────────────

@click.command()
@click.option('--schema',   '-s', default='schema.yaml',   show_default=True, help='Path to API schema YAML')
@click.option('--language', '-l', required=True, type=click.Choice(['node', 'python', 'go']), help='Target language')
@click.option('--output',   '-o', default='./output',      show_default=True, help='Output directory')
@click.option('--clean',          is_flag=True, default=False, help='Remove output dir before generating')
def main(schema, language, output, clean):
    """Generate a production-ready microservice from a schema definition."""
    schema_path   = Path(schema).resolve()
    output_dir    = Path(output).resolve()
    script_dir    = Path(__file__).parent
    template_root = script_dir / 'templates'
    helm_root     = script_dir / '..' / 'helm' / 'microservice'

    if not schema_path.exists():
        click.echo(f"[ERROR] Schema file not found: {schema_path}", err=True)
        sys.exit(1)

    with open(schema_path) as f:
        schema_data = yaml.safe_load(f)

    context = build_context(schema_data, language)
    svc_name = context['service']['name_kebab']

    click.echo(f"\n Generating '{svc_name}' ({language})")
    click.echo(f"  schema  : {schema_path}")
    click.echo(f"  output  : {output_dir}\n")

    if clean and output_dir.exists():
        shutil.rmtree(output_dir)

    output_dir.mkdir(parents=True, exist_ok=True)

    render_templates(language, context, output_dir, template_root)
    render_helm_values(context, output_dir, helm_root)

    click.echo(f"\n Done — {output_dir}\n")

if __name__ == '__main__':
    main()
