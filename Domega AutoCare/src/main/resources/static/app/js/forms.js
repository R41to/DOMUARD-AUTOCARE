// Forms shared by several screens.
import { get, post, put } from './api.js';
import { openForm, options, enumOptions, toast } from './ui.js';

export function openCustomerForm(existing, onSaved) {
    openForm({
        title: existing ? 'Edit customer' : 'New customer',
        submitLabel: existing ? 'Save changes' : 'Add customer',
        values: existing || {},
        fields: [
            { name: 'firstName', label: 'First name', required: true, maxlength: 50, col: 'col-sm-6', autocomplete: 'off' },
            { name: 'lastName', label: 'Last name', required: true, maxlength: 50, col: 'col-sm-6', autocomplete: 'off' },
            { name: 'phone', label: 'Mobile number', type: 'tel', required: true, placeholder: '0917 123 4567', col: 'col-sm-6',
              pattern: '[0-9+\\(\\)\\- ]{7,20}', message: 'Phone must be 7-20 digits (+, -, spaces and brackets allowed).' },
            { name: 'email', label: 'Email', type: 'email', maxlength: 100, col: 'col-sm-6' },
            { name: 'address', label: 'Address', maxlength: 255 }
        ],
        onSubmit: async (data) => {
            const saved = existing ? await put(`/api/customers/${existing.id}`, data) : await post('/api/customers', data);
            toast(existing ? 'Customer updated' : `${saved.fullName} added`);
            onSaved?.(saved);
        }
    });
}

export async function openVehicleForm(existing, { customerId } = {}, onSaved) {
    const customers = await get('/api/customers');
    const thisYear = new Date().getFullYear();
    openForm({
        title: existing ? `Edit ${existing.plateNumber}` : 'New vehicle',
        submitLabel: existing ? 'Save changes' : 'Add vehicle',
        size: 'lg',
        values: existing || { customerId, fuelType: 'GASOLINE', transmission: 'AUTOMATIC', odometerKm: 0, year: thisYear },
        fields: [
            { name: 'customerId', label: 'Owner', type: 'select', required: true, cast: 'int',
              options: options(customers, 'id', (c) => `${c.fullName} — ${c.phone}`),
              help: existing ? 'Changing the owner transfers the vehicle.' : '' },
            { name: 'plateNumber', label: 'Plate number', required: true, maxlength: 15, col: 'col-sm-4', placeholder: 'ABC 1234' },
            { name: 'make', label: 'Make', required: true, maxlength: 50, col: 'col-sm-4', placeholder: 'Toyota' },
            { name: 'model', label: 'Model', required: true, maxlength: 50, col: 'col-sm-4', placeholder: 'Vios' },
            { name: 'year', label: 'Year', type: 'number', required: true, min: 1950, max: thisYear + 1, col: 'col-sm-4' },
            { name: 'color', label: 'Color', maxlength: 30, col: 'col-sm-4' },
            { name: 'odometerKm', label: 'Odometer (km)', type: 'number', required: true, min: 0, col: 'col-sm-4' },
            { name: 'fuelType', label: 'Fuel', type: 'select', required: true, placeholderOption: false,
              options: enumOptions(['GASOLINE', 'DIESEL', 'HYBRID']), col: 'col-sm-6' },
            { name: 'transmission', label: 'Transmission', type: 'select', required: true, placeholderOption: false,
              options: enumOptions(['AUTOMATIC', 'MANUAL', 'CVT']), col: 'col-sm-6' },
            { name: 'vin', label: 'VIN', maxlength: 17, help: '17 characters, no I, O or Q.',
              pattern: '[A-HJ-NPR-Za-hj-npr-z0-9]{17}', message: 'VIN must be 17 characters (no I, O or Q).' }
        ],
        onSubmit: async (data) => {
            if (data.vin) data.vin = data.vin.toUpperCase();
            if (data.plateNumber) data.plateNumber = data.plateNumber.toUpperCase();
            const saved = existing ? await put(`/api/vehicles/${existing.id}`, data) : await post('/api/vehicles', data);
            toast(existing ? 'Vehicle updated' : `${saved.plateNumber} added`);
            onSaved?.(saved);
        }
    });
}
